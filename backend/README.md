# 后端代码导航

Spring Boot 3.5 + Spring Security + Spring Data JPA。入口：`src/main/java/com/ec/platform/EcApplication.java`。

## 业务分包

| 包 | 内容 |
|---|---|
| `auth/` | 登录、注册、Session 主体 |
| `admin/` | 管理员账号、店铺、分类商品、评价举报、趋势/日志 |
| `catalog/` | 店铺、公开商品、商家商品、SKU、库存 |
| `menu/` | 今日菜单（按店铺+日期） |
| `cart/` | 购物车（用户级，接口按店分组） |
| `order/` | 订单、支付、发货、售后 |
| `review/` | 评价、商家回复、举报 |
| `subscription/` | 午餐订阅与按店预留 |
| `ai/` | AI 店长简报/回复/海报 |
| `customer/` | 顾客分层与提醒 |
| `config/` | 安全、种子数据、店铺停用过滤器 |
| `common/` | 统一响应、分页、异常 |

## 运行与测试

```bash
# 开发（H2）
./mvnw spring-boot:run

# 测试（H2）
./mvnw test

# MySQL（先执行 db/schema.sql + seed.sql；M8 库先迁移 db/migration-m9.sql）
SPRING_PROFILES_ACTIVE=mysql,local ./mvnw spring-boot:run
```

M9 隔离测试：`src/test/java/com/ec/platform/m9/M9MultiShopIntegrationTest.java`。
