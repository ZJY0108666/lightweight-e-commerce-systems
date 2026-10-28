# API 契约 v0.2（M1）

- Base URL：`/api`
- 请求/响应：`application/json; charset=UTF-8`
- 认证：服务端 Session，浏览器自动携带 `JSESSIONID`；前端请求必须 `withCredentials`
- 金额：全部为**整数分**（`priceCents`、`totalCents`、`subtotalCents`），前端负责格式化
- 统一响应：

```json
{ "code": 0, "message": "ok", "data": {} }
```

`code = 0` 表示成功；失败时 HTTP 状态码同时表达错误类型。

## 1. 公开商品接口（游客可访问）

### GET `/api/shop`

返回单商家店铺信息。

### GET `/api/categories`

返回启用的一级分类。

### GET `/api/products`

Query：

| 参数 | 说明 |
|---|---|
| `keyword` | 标题/副标题模糊搜索，可空 |
| `categoryId` | 一级分类 ID，可空 |
| `sort` | `newest`（默认）/ `priceAsc` / `priceDesc` |
| `page` | 1 起 |
| `size` | 1—50，默认 12 |

返回 `PageResult<ProductSummary>`：

```json
{
  "items": [
    {
      "id": 8,
      "title": "黑椒牛肉卷",
      "subtitle": "现卷 · 黑椒 · 可双份",
      "mainImage": "/products/beef-wrap.svg",
      "priceCents": 2600,
      "totalStock": 32,
      "soldOut": false,
      "valid": true,
      "categoryId": 4,
      "categoryName": "热食"
    }
  ],
  "total": 8,
  "page": 1,
  "size": 12
}
```

### GET `/api/products/{id}`

返回 `ProductDetail`，包含 `description`、`shopName` 和 `skus: SkuDto[]`。下架商品返回 `404`。

## 2. 认证

### POST `/api/auth/register`

```json
{ "username": "alice_01", "password": "Alice@123", "nickname": "Alice", "phone": "13900001111" }
```

- `username`：4—20 位字母/数字/下划线
- `password`：6—30 位
- `phone`：可选
- 注册成功自动登录，返回 `AuthUserDto`；重复用户名返回 `409`

### POST `/api/auth/login`

```json
{ "username": "consumer", "password": "Consumer@123" }
```

成功返回 `AuthUserDto`：

```json
{
  "id": 1,
  "username": "consumer",
  "nickname": "小达",
  "role": "CONSUMER",
  "roleLabel": "消费者",
  "shopId": null
}
```

失败：`401`（用户名/密码错误、账号禁用）。

### GET `/api/auth/me`

需要登录，返回当前 `AuthUserDto`。

### POST `/api/auth/logout`

需要登录，清除服务端 Session。

## 3. 个人资料（CONSUMER）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/profile` | 昵称、脱敏手机号、角色 |
| PUT | `/api/profile` | 请求 `{ "nickname": "新昵称" }` |
| PUT | `/api/profile/password` | `{ "oldPassword": "...", "newPassword": "..." }` |

## 4. 收货地址（CONSUMER）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/addresses` | 本人地址列表，默认地址在前 |
| POST | `/api/addresses` | 新增；首条自动默认 |
| PUT | `/api/addresses/{id}` | 编辑 |
| DELETE | `/api/addresses/{id}` | 删除；删默认后自动补一个默认 |
| PUT | `/api/addresses/{id}/default` | 设为默认 |

请求体：

```json
{ "receiver": "小达", "phone": "13800001234", "addressLine": "上海市徐汇区…", "isDefault": true }
```

## 5. 收藏（CONSUMER）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/favorites` | 收藏商品列表；下架商品 `valid=false` |
| POST | `/api/favorites/{spuId}` | 收藏 |
| DELETE | `/api/favorites/{spuId}` | 取消收藏 |

## 6. 购物车（CONSUMER）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/cart` | 购物车条目，含实时价格/库存/失效标记 |
| GET | `/api/cart/count` | `{ "count": 3 }`，按数量汇总 |
| POST | `/api/cart` | `{ "skuId": 11, "quantity": 1 }` |
| PUT | `/api/cart/{id}` | `{ "quantity": 2 }` |
| DELETE | `/api/cart/{id}` | 移除 |

规则：购物车不锁库存/价格；加购时校验当前库存和商品状态；结算时再次校验。

## 7. 订单（CONSUMER）

### POST `/api/orders`

```json
{
  "addressId": 1,
  "items": [{ "skuId": 11, "quantity": 1 }],
  "clientRequestId": "uuid-from-frontend"
}
```

- `clientRequestId` 必填，用于防重复提交；同一用户重复请求返回同一订单
- 服务端重新校验商品上架、SKU 有效、库存足够
- 保存商品快照和地址快照；金额按当前 SKU 单价计算
- 下单不扣库存；支付成功才扣

### 其它订单接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/orders?status=&page=1&size=10` | 本人订单分页 |
| GET | `/api/orders/{orderNo}` | 本人订单详情 |
| POST | `/api/orders/{orderNo}/cancel` | 仅待支付可取消 |
| POST | `/api/orders/{orderNo}/pay` | `{ "result": "SUCCESS" \| "FAILURE" }` |
| POST | `/api/orders/{orderNo}/confirm` | 仅待收货可确认 |

支付规则：

- `FAILURE`：订单保持待支付，可重试
- `SUCCESS`：复核并扣减库存，订单转待发货；重复成功请求幂等，不重复扣库存
- 待支付超过 2 分钟（dev）自动取消；生产口径 30 分钟

### 订单状态

`PENDING_PAYMENT` 待支付、`PENDING_SHIPMENT` 待发货、`PENDING_RECEIPT` 待收货、`COMPLETED` 已完成、`AFTER_SALE` 售后中、`REFUNDED` 已退款、`CANCELLED` 已取消。

## 8. 商家订单（MERCHANT）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/orders?status=&page=1&size=20` | 本店订单 |
| GET | `/api/merchant/orders/{orderNo}` | 本店订单详情 |
| POST | `/api/merchant/orders/{orderNo}/ship` | 发货 |

发货请求：

```json
{ "logisticsCompany": "顺丰速运", "logisticsNo": "SF123456789" }
```

只允许本店、待发货订单；发货后订单转待收货，并记录物流信息。

## 9. 错误码

| HTTP | 场景 |
|---:|---|
| 400 | 参数错误、状态不允许、库存不足、重复/非法操作 |
| 401 | 未登录、会话失效、用户名密码错误、账号禁用 |
| 403 | 角色不匹配、越权访问 |
| 404 | 商品/订单/地址不存在，或不属于当前用户 |
| 409 | 用户名已存在 |
| 500 | 未预期异常 |

## 10. 演示工具（ADMIN）

### POST `/api/demo/timeouts/run`

管理员手动触发一次超时扫描，返回：

```json
{ "cancelled": 1, "completed": 0 }
```

用于课堂演示，避免现场等待 2/3 分钟；消费者/商家调用返回 `403`。

## 11. 演示时间与后续

- dev：待支付 2 分钟自动取消，发货后 3 分钟自动确认收货
- 生产默认：30 分钟、7 天（`application.yml`）
- 定时扫描每 15 秒（dev）/ 30 秒（生产）
- M2 将加入三种售后及其 8 个状态、售后超时规则
- M3 将加入评价、回复、举报、站内消息和管理端
