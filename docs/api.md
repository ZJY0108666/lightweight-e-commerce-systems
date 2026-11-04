# API 契约 v0.9（M1—M9）

- Base URL：`/api`
- 请求/响应：`application/json; charset=UTF-8`
- 认证：服务端 Session，浏览器自动携带 `JSESSIONID`；前端请求必须 `withCredentials`
- 金额：全部为**整数分**（`priceCents`、`totalCents`、`subtotalCents`），前端负责格式化
- OpenAPI：启动后访问 `/swagger-ui/index.html`，JSON 契约在 `/v3/api-docs`
- 统一响应：

```json
{ "code": 0, "message": "ok", "data": {} }
```

`code = 0` 表示成功；失败时 HTTP 状态码同时表达错误类型。

## 0. M9 多商家接口（游客可访问）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/shops` | 营业中店铺列表 |
| GET | `/api/shops/{shopId}` | 店铺公开信息；不存在/停用 404 |
| GET | `/api/shops/{shopId}/products` | 本店在售商品，筛选/排序参数与原 `/api/products` 相同 |
| GET | `/api/shops/{shopId}/products/{id}` | 本店商品详情；跨店/停用 404 |
| GET | `/api/shops/{shopId}/daily-menu?date=` | 本店今日菜单 |
| GET | `/api/shops/{shopId}/products/{spuId}/reviews?page=&size=` | 本店商品评价；跨店/停用/下架 404 |

兼容别名（M9 期间保留）：`/api/shop`、`/api/products`、`/api/products/{id}`、`/api/products/{spuId}/reviews`、`/api/daily-menu` 指向默认营业中店（1 号店）。

**M9 DTO 变化：**

- `ProductSummaryDto` 增加 `shopId/shopName`。
- `CartItemDto` 增加 `shopId/shopName/shopActive`；停用店 `valid=false`、`invalidReason="店铺已停用"`。
- `OrderDto` 增加 `shopName`（已有 `shopId`）。
- `AfterSaleDto`、`SubscriptionDto` 增加 `shopId/shopName`。
- `ReviewDto` 增加 `shopId/shopName`。
- `AdminUserDto` 增加 `shopName`；新增 `AdminShopDto`。
- 管理员店铺接口：`GET/POST /api/admin/shops`、`PUT /api/admin/shops/{id}`、`POST /api/admin/shops/{id}/status`；创建商家 `POST /api/admin/accounts/merchants` 增加必填 `shopId`。
- 跨店商家资源统一 404；同店业务非法状态 400；停用前存在未完成订单/售后/ACTIVE 订阅返回 409；停用店消费者写操作 400。

### GET `/api/shop`

返回默认营业中店铺信息（兼容别名）。

### GET `/api/categories`

返回启用的一级分类。

### GET `/api/products`

Query：

| 参数 | 说明 |
|---|---|
| `keyword` | 标题/副标题模糊搜索，可空 |
| `categoryId` | 一级分类 ID，可空 |
| `sort` | `newest`（默认）/ `priceAsc` / `priceDesc` |
| `minPriceCents` | 最低价（分），按商品最低规格价筛选，可空 |
| `maxPriceCents` | 最高价（分），按商品最低规格价筛选，可空 |
| `inStock` | `true` 时只返回至少一个有效 SKU 有库存的商品 |
| `goal` | 目标标签：`FAT_LOSS` / `MUSCLE_GAIN` / `BALANCED`，可空 |
| `dietTag` | 饮食标签：`HIGH_PROTEIN` / `LOW_CALORIE` / `VEGETARIAN` / `GLUTEN_FREE` / `DAIRY_FREE`，可空 |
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
- `password`：8—30 位，必须同时包含字母和数字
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

失败：`401`（用户名/密码错误、账号禁用）；同一用户名连续失败 5 次后锁定 5 分钟，锁定期间返回 `429`。
每次登录成功/失败都会写入登录审计（账号、结果、原因、IP、User-Agent、时间）。

### GET `/api/auth/me`

需要登录，返回当前 `AuthUserDto`。

### POST `/api/auth/logout`

需要登录，清除服务端 Session。

## 3. 个人资料（CONSUMER）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/profile` | 昵称、脱敏手机号、角色 |
| PUT | `/api/profile` | 请求 `{ "nickname": "新昵称" }` |
| PUT | `/api/profile/password` | 任意已登录角色：`{ oldPassword, newPassword }`；新密码需 8—30 位且含字母数字；修改后旧会话立即失效 |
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
| GET | `/api/orders?status=&keyword=&from=YYYY-MM-DD&to=YYYY-MM-DD&page=1&size=10` | 本人订单分页；`keyword` 匹配订单号/收货人，`from`/`to` 为下单日期闭区间 |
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
| GET | `/api/merchant/orders?status=&keyword=&from=YYYY-MM-DD&to=YYYY-MM-DD&page=1&size=20` | 本店订单；`keyword` 匹配订单号/收货人/手机号 |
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
| 401 | 未登录、会话失效、密码已变更、用户名密码错误、账号禁用 |
| 403 | 角色不匹配、越权访问 |
| 404 | 商品/订单/地址不存在，或不属于当前用户 |
| 409 | 用户名已存在 |
| 429 | 登录失败次数过多，账号临时锁定 |
| 500 | 未预期异常 |

## 10. 售后（CONSUMER）

### POST `/api/orders/{orderNo}/after-sales`

请求：

```json
{ "type": "RETURN_REFUND", "reason": "商品有质量问题" }
```

类型：

- `ONLY_REFUND` 仅退款
- `RETURN_REFUND` 退货退款
- `EXCHANGE` 换货

规则：

- 每笔订单最多一次售后
- 待发货：只能申请仅退款
- 已完成：完成后 7 天内可申请三种
- 待收货：不开放售后（400）
- 申请成功后订单进入 `AFTER_SALE`

响应 `AfterSaleDto`，包含 8 个售后状态、类型、原因、退款金额、退货地址/物流、换出 SKU、补发物流、各截止时间和订单明细。

### 其它消费者售后接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/after-sales?status=&keyword=&from=YYYY-MM-DD&to=YYYY-MM-DD&page=1&size=10` | 本人售后分页；`keyword` 匹配售后单号/订单号/原因 |
| GET | `/api/after-sales/{afterSaleNo}` | 售后详情/进度 |
| GET | `/api/after-sales/by-order/{orderNo}` | 按订单查售后；订单详情页用 |
| POST | `/api/after-sales/{afterSaleNo}/cancel` | 仅在待商家审核时可撤销 |
| POST | `/api/after-sales/{afterSaleNo}/return-logistics` | 待买家退货时填写退货物流 |

退货物流请求：

```json
{ "logisticsCompany": "中通", "logisticsNo": "ZT123456" }
```

### 售后状态（8）

`PENDING_MERCHANT_REVIEW` 待商家审核、`PENDING_BUYER_RETURN` 待买家退货、`PENDING_MERCHANT_RECEIPT` 待商家收货、`PENDING_RESHIP` 待商家补发、`REFUNDING` 退款中、`COMPLETED` 售后完成、`REJECTED` 已拒绝、`CLOSED` 已关闭。

## 11. 商家售后（MERCHANT）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/after-sales?status=&keyword=&from=YYYY-MM-DD&to=YYYY-MM-DD&page=1&size=20` | 本店售后列表；`keyword` 匹配售后单号/订单号/原因 |
| GET | `/api/merchant/after-sales/{afterSaleNo}` | 本店售后详情 |
| GET | `/api/merchant/after-sales/{afterSaleNo}/exchange-skus` | 换货可选换出 SKU |
| POST | `/api/merchant/after-sales/{afterSaleNo}/approve` | 同意售后 |
| POST | `/api/merchant/after-sales/{afterSaleNo}/reject` | `{ "reason": "..." }` |
| POST | `/api/merchant/after-sales/{afterSaleNo}/receive` | 确认收到退货 |
| POST | `/api/merchant/after-sales/{afterSaleNo}/reship` | 换货补发 |
| POST | `/api/merchant/after-sales/{afterSaleNo}/complete-refund` | 模拟退款完成 |

同意规则：

- 仅退款：待商家审核 → 退款中
- 退货退款 / 换货：待商家审核 → 待买家退货，并写入退货地址和退货截止
- 拒绝：售后已拒绝，订单回到申请前状态
- 商家收货：退货退款 → 退款中；换货 → 待商家补发
- 换货补发：扣减换出 SKU 库存，售后完成，订单已完成
- 完成退款：订单已退款；按类型回补库存

补发请求：

```json
{
  "exchangeSkuId": 12,
  "quantity": 1,
  "logisticsCompany": "顺丰速运",
  "logisticsNo": "SF123456"
}
```

库存规则：

- 待发货仅退款完成：回补库存
- 已完成仅退款：不回补库存（商品由消费者保留）
- 退货退款完成：回补库存
- 换货补发：扣换出 SKU 库存，退回原商品不自动回补

## 12. 演示工具（ADMIN）

### POST `/api/demo/timeouts/run`

管理员手动触发一次超时扫描，返回：

```json
{ "cancelled": 1, "completed": 0 }
```

用于课堂演示，避免现场等待 2/3 分钟；消费者/商家调用返回 `403`。

## 13. 演示时间与后续

- dev：待支付 2 分钟自动取消，发货后 3 分钟自动确认收货
- dev 售后：审核 2 分钟自动同意，退货 3 分钟超时关闭，商家收货 3 分钟自动确认，补发 2 分钟提醒
- 生产默认：30 分钟 / 7 天；售后 48 小时 / 7 天 / 7 天 / 48 小时（`application.yml`）
- 定时扫描每 15 秒（dev）/ 30 秒（生产）
- M3 已加入评价、回复、举报、站内消息、商家商品/库存后台和管理端；见下文

## 14. 商品评价（公开 / CONSUMER）

### GET `/api/products/{spuId}/reviews?page=1&size=5`

游客可访问。只返回未隐藏评价，附带商家回复：

```json
{
  "averageRating": 4.5,
  "total": 2,
  "page": 1,
  "size": 5,
  "items": [
    {
      "id": 12,
      "orderItemId": 33,
      "orderNo": "EC202610291210001234",
      "spuId": 1,
      "spuTitle": "香煎鸡胸藜麦碗",
      "skuName": "标准份",
      "reviewerNickname": "小**",
      "rating": 5,
      "content": "份量足，味道很好",
      "hidden": false,
      "reply": { "id": 3, "content": "谢谢支持", "createdAt": "..." },
      "reportedByMe": false,
      "canReport": true,
      "myReportStatus": null,
      "pendingReportCount": 0
    }
  ]
}
```

- `averageRating` 只统计未隐藏评价，保留一位小数
- `canReport` 仅在“当前登录消费者不是作者、未隐藏、未举报过”时为 true
- 商品详情 `ProductDetail` 另含 `averageRating`、`reviewCount`

### POST `/api/orders/{orderNo}/reviews`（CONSUMER）

```json
{ "orderItemId": 33, "rating": 5, "content": "份量足，味道很好" }
```

规则：

- 订单必须为 `COMPLETED`，已退款/售后中/未完成不可评价
- 完成后 30 天内；换货完成的自换货完成起重新计算 30 天
- 每条订单明细只能评价一次，评价后 `items[].reviewed = true`
- 评分 1—5，文字 1—500 字；不做图片和追评
- 隐藏评价不计入平均分，且前台不展示

### GET `/api/reviews/mine?page=1&size=10`（CONSUMER）

当前消费者的评价分页，按创建时间倒序；包含商品快照、商家回复、是否被平台隐藏及隐藏原因，供个人中心「我的评价」使用。

### GET `/api/orders/{orderNo}/reviews`（CONSUMER）

返回本人该订单的评价（含已被平台隐藏的评价，用于订单详情展示“已评价/已隐藏”）。

### POST `/api/reviews/{reviewId}/report`（CONSUMER）

```json
{ "reason": "疑似广告内容" }
```

- 只能举报他人已发布且未隐藏的评价
- 每人每条评价一次；举报不立即隐藏，由管理员处理

## 15. 商家评价（MERCHANT）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/reviews?replyStatus=UNREPLIED\|REPLIED&keyword=&page=1&size=10` | 本店评价；含隐藏评价但不可回复 |
| POST | `/api/merchant/reviews/{reviewId}/reply` | `{ "content": "..." }`，每条一次 |

规则：仅本店；不能删除/修改/隐藏评价；隐藏评价不允许回复；回复后消费者收到站内消息。

## 16. 管理端评价与举报（ADMIN）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/reviews?hidden=true\|false&keyword=&page=1&size=10` | 全量评价（含隐藏） |
| POST | `/api/admin/reviews/{reviewId}/hide` | `{ "reason": "..." }`，隐藏为终态，本期不恢复 |
| GET | `/api/admin/reports?status=PENDING\|HIDDEN\|REJECTED&page=1&size=10` | 举报列表 |
| POST | `/api/admin/reports/{reportId}/handle` | `{ "action": "HIDE_REVIEW\|REJECT", "reason": "..." }` |

规则：

- 管理员不改评价文字或评分；隐藏后前台不展示、不计分、不能恢复
- 处理举报时选择隐藏：同一评价的所有待处理举报合并为“已隐藏评价”
- 处理举报时选择驳回：该举报为“已驳回”，评价继续展示
- 处理结果通知举报人；隐藏评价同时通知评价作者和商家
- 隐藏/处理举报均写入操作日志

## 17. 站内消息（CONSUMER / MERCHANT）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/messages?type=ORDER\|AFTER_SALE\|REVIEW\|REPORT&page=1&size=10` | 本人消息分页，最新在前 |
| GET | `/api/messages/unread-count` | 未读数 `{ "count": 3 }` |
| POST | `/api/messages/{id}/read` | 标记单条已读（仅本人） |
| POST | `/api/messages/read-all` | 全部标记已读，返回 `{ "updated": n }` |

触发节点：支付成功/商家新订单、发货、订单完成/自动确认/超时取消；售后申请、审核、退货物流、收货、补发、退款完成、超时提醒；评价发布、商家回复、评价被隐藏；举报处理结果。仅站内消息，不接外部推送。

## 18. 商家运营后台（MERCHANT）

### 店铺

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/shop` | 本店名称/简介/联系方式/退货地址 |
| PUT | `/api/merchant/shop` | `{ name, intro, contact, returnAddress }`；保存后前台展示同步 |

### 商品 / SKU

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/products?status=&keyword=&page=1&size=10` | 本店商品，含下架/强制下架 |
| GET | `/api/merchant/products/{id}` | 本店商品详情与全部 SKU |
| POST | `/api/merchant/products` | 新增 SPU + SKU |
| PUT | `/api/merchant/products/{id}` | 编辑 SPU/SKU；已存在 SKU 不删除，可停用 |
| POST | `/api/merchant/products/{id}/status` | `{ "status": "ON_SALE"\|"OFF_SALE" }` |
| POST | `/api/merchant/products/image` | multipart `file`；JPG/PNG/WebP ≤2MB，返回 `{ "url": "/uploads/..." }` |

请求体示例：

```json
{
  "title": "香煎鸡胸藜麦碗",
  "subtitle": "高蛋白 · 低负担",
  "description": "商品介绍",
  "categoryId": 2,
  "mainImage": "/products/quinoa-bowl.svg",
  "status": "ON_SALE",
  "skus": [{ "id": 1, "name": "标准份", "priceCents": 3200, "stock": 30, "active": true }]
}
```

规则：

- 一个 SPU 至少一个 SKU，至少一个启用 SKU；分类必须启用
- 平台强制下架期间，商家不能自行上架或修改上架状态
- 图片保存到本地 `uploads/`，通过 `/uploads/**` 访问

### 库存

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/inventory?keyword=&stockState=LOW\|OUT&page=1&size=20` | 本店 SKU 库存；`LOW` = 1—5 件，`OUT` = 已售罄 |
| POST | `/api/merchant/inventory/{skuId}/stock` | `{ "stock": 30, "reason": "盘点补货" }` |
| GET | `/api/merchant/inventory/logs?page=1&size=20` | 库存变更记录 |

库存变更记录来源：手工调整、新建商品、商品编辑、支付扣减、售后退款回补、换货补发扣减；库存不得为负。

### 经营概览（FR-031 Should）

`GET /api/merchant/overview` 返回本店订单数、待发货/待收货/已完成/已退款、进行中售后、评价数/待回复数、成交金额（已支付未退款）。

## 19. 管理端治理（ADMIN）

### 账号

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/accounts?role=CONSUMER\|MERCHANT&keyword=&status=ACTIVE\|DISABLED&page=1&size=10` | 消费者/商家账号 |
| POST | `/api/admin/accounts/{id}/status` | `{ "status": "ACTIVE\|DISABLED", "reason": "..." }` |
| POST | `/api/admin/accounts/{id}/reset-password` | 重置消费者/商家密码：`{ "newPassword": "..." }`（8—30 位含字母数字），写操作日志，目标账号旧会话立即失效 |
| POST | `/api/admin/accounts/merchants` | 创建商家：`{ username, password, nickname, phone? }` |

- 管理员账号不在治理范围（404）；禁用后已登录会话立即失效（401）
- 单商家演示：新商家自动绑定唯一店铺；商家不开放自助注册
- 禁用/恢复/创建商家均写操作日志

### 分类与商品监管

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/categories` | 全部分类（含停用）与商品数 |
| POST | `/api/admin/categories` | `{ name, sortOrder, active }` |
| PUT | `/api/admin/categories/{id}` | 编辑名称/排序/启停；停用不影响历史订单 |
| GET | `/api/admin/products?status=&keyword=&page=1&size=10` | 全量商品 |
| POST | `/api/admin/products/{id}/force-off` | `{ "reason": "..." }` 强制下架 |
| POST | `/api/admin/products/{id}/restore` | `{ "reason": "..." }` 解除强制下架，恢复商家原状态 |

### 订单 / 售后只读

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/orders?status=&keyword=&page=1&size=10` | 全量订单 |
| GET | `/api/admin/orders/{orderNo}` | 订单详情 |
| GET | `/api/admin/after-sales?status=&keyword=&page=1&size=10` | 全量售后 |
| GET | `/api/admin/after-sales/{afterSaleNo}` | 售后详情 |

管理端**不提供**修改订单金额/状态、售后状态、发货、退款等写接口；管理员调用消费者/商家交易接口返回 `403`。

### 平台数据与日志（FR-040 / FR-041 Should）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/overview` | 账号、商品、订单/售后状态分布、评价/举报、成交金额聚合 |
| GET | `/api/admin/trends?from=YYYY-MM-DD&to=YYYY-MM-DD` | 经营趋势：逐日订单/成交/新增用户/售后、区间汇总、热销商品 TOP5；默认近 7 天，最多 90 天 |
| GET | `/api/admin/logs?action=&from=YYYY-MM-DD&to=YYYY-MM-DD&page=1&size=20` | 治理动作日志，只读；对象/操作者/原因/时间；`from`/`to` 按创建日期闭区间 |
| GET | `/api/admin/logs/export?action=&from=&to=` | 按当前筛选导出 CSV（UTF-8 BOM，最多 5000 条） |
| GET | `/api/admin/login-audits?username=&success=true\|false&from=&to=&page=1&size=20` | 登录审计：账号、结果、失败原因、IP、User-Agent、时间 |

治理动作：禁用账号、恢复账号、重置密码、创建商家、新增/编辑分类、强制下架/恢复商品、隐藏评价、处理举报。日志不可删除或修改。

## 21. 今日菜单、午餐订阅与 AI 店长（M6）

### 今日菜单

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/daily-menu?date=YYYY-MM-DD` | 公开今日菜单：截单时间、自提说明、每款剩余份数/售罄、默认 SKU、营养/目标标签 |
| GET | `/api/merchant/daily-menu?date=` | 商家菜单编辑数据：已选商品、份数、已售、候选在售商品 |
| PUT | `/api/merchant/daily-menu` | `{ date, cutoffAt, pickupNote?, published, items:[{spuId,quota,sortOrder}] }`；今日起 7 天内，最多 12 款 |

支付成功时以原子更新扣减当日菜单份数；份数不足返回 `400`。菜单份数是独立于 SKU 库存的“今日限量”。

### 午餐订阅（预约自提 MVP）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/subscriptions/mine` | 我的订阅 |
| POST | `/api/subscriptions` | `{ spuId, pickupSlot, weekdays:[MON..SUN], startDate, quantity }` |
| POST | `/api/subscriptions/{id}/pause` | 暂停 |
| POST | `/api/subscriptions/{id}/resume` | 恢复 |
| POST | `/api/subscriptions/{id}/cancel` | 取消 |
| GET | `/api/merchant/subscriptions?date=` | 商家按日备餐汇总与取餐名单 |

自提时段：`11:30-12:00` / `12:00-12:30` / `12:30-13:00`。当前为预约制、线下结算。

### AI 店长（MERCHANT）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/ai/daily-brief?date=` | 今日/昨日订单成交、菜单已售、订阅备餐、低库存、低分评价、备货建议、热销榜、经营简报 |
| POST | `/api/merchant/ai/review-reply` | `{ reviewId }` → 评价回复草稿 |
| GET | `/api/merchant/ai/poster?date=` | 今日菜单海报文案 |

配置 `EC_AI_ENABLED` / `EC_AI_API_KEY` / `EC_AI_BASE_URL` / `EC_AI_MODEL` 时调用 OpenAI 兼容接口润色；否则返回规则化结果，不影响功能。

### 顾客运营（MERCHANT）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/merchant/customers/segments` | 按订单分层：新客/常客/沉睡客/高价值，含订单数、消费、最近下单 |
| POST | `/api/merchant/customers/remind` | `{ userIds:[...] }`，最多 50 位，发送“今日菜单已更新”站内消息 |

## 20. M3 DTO 变更

- `OrderDto` 增加 `reviewDeadline`（评价截止时间，换货按换货完成时间计算）、`userId`、`shopId`
- `OrderItemDto` 增加 `id`（订单明细 ID，评价用）、`reviewed`
- `ProductDetail` 增加 `averageRating`、`reviewCount`
- 新增 `ReviewDto`、`ProductReviewsDto`、`ReportDto`、`MessageDto`、`MerchantProduct*`、`MerchantInventoryDto`、`StockLogDto`、`AdminUserDto`、`AdminCategoryDto`、`AdminProductDto`、`AdminOverviewDto`、`OperationLogDto`
- M5.4—M5.6 新增 `LoginAuditDto`、`AdminTrendDto`（含 `AdminDailyTrendDto`、`AdminTopProductDto`）；订单/售后/商品/库存/日志接口增加筛选参数；密码策略统一为 8—30 位含字母与数字
- M6 的 `ProductSummaryDto/ProductDetailDto` 增加 `calories/proteinGrams/carbsGrams/fatGrams/allergens/dietTags/goalTags`；新增 `DailyMenu*`、`Subscription*`、`Ai*`、`CustomerSegment*` DTO
