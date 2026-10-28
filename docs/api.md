# API 契约 v0.1（M0）

- Base URL：`/api`
- 请求/响应：`application/json; charset=UTF-8`
- 认证：服务端 Session，浏览器自动携带 `JSESSIONID`；前端请求必须 `withCredentials`
- 统一响应：

```json
{ "code": 0, "message": "ok", "data": {} }
```

`code = 0` 表示成功；失败时 HTTP 状态码同时表达错误类型，`data` 为 `null`。

## 1. 健康检查

### GET `/api/health`

无需登录。

```json
{
  "code": 0,
  "message": "ok",
  "data": { "status": "UP", "app": "ec-platform", "time": "2026-10-28T18:57:12" }
}
```

## 2. 认证

### POST `/api/auth/login`

无需登录。

请求：

```json
{ "username": "consumer", "password": "Consumer@123" }
```

成功：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": 1,
    "username": "consumer",
    "nickname": "小达",
    "role": "CONSUMER",
    "roleLabel": "消费者",
    "shopId": null
  }
}
```

失败：
- `400` 参数为空
- `401` 用户名/密码错误
- `401` 账号已被禁用

### GET `/api/auth/me`

需要登录。返回当前用户，结构同上。未登录返回 `401`。

### POST `/api/auth/logout`

需要登录。清除服务端 Session，返回：

```json
{ "code": 0, "message": "ok", "data": null }
```

## 3. M0 角色冒烟接口

仅用于验证 RBAC，M1 起由真实业务接口替代。

| 方法 | 路径 | 允许角色 |
|---|---|---|
| GET | `/api/role/consumer` | CONSUMER |
| GET | `/api/role/merchant` | MERCHANT |
| GET | `/api/role/admin` | ADMIN |

越权返回 `403`：

```json
{ "code": 403, "message": "没有权限访问该资源", "data": null }
```

未登录访问受保护接口返回 `401`：

```json
{ "code": 401, "message": "未登录或会话已失效", "data": null }
```

## 4. 演示账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 消费者 | `consumer` | `Consumer@123` |
| 商家 | `merchant` | `Merchant@123` |
| 管理员 | `admin` | `Admin@123` |

## 5. curl 示例

```bash
curl -c cookies.txt -H "Content-Type: application/json" \
  -d '{"username":"consumer","password":"Consumer@123"}' \
  http://localhost:8080/api/auth/login

curl -b cookies.txt http://localhost:8080/api/auth/me
curl -b cookies.txt http://localhost:8080/api/role/consumer
curl -b cookies.txt -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/role/merchant
```

## 6. 后续批次（拟）

- M1：`/categories`、`/products`、`/favorites`、`/cart`、`/addresses`、`/orders`、`/payments`
- M2：`/after-sales`、商家售后处理
- M3：`/reviews`、`/reports`、`/messages`、管理员治理接口

接口实现后在本文件补请求/响应示例，并保持与 SRS FR 编号对应。
