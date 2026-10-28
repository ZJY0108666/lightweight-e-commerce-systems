# 轻量级电商系统（课程 MVP）

单商家店铺演示版：消费者、商家、管理员三角色，覆盖浏览、购物车、下单、模拟支付、发货、收货、三种售后、评价、回复、举报与平台治理。

需求基线来自课程小组的 PRD / SRS / EC-SPEC。本仓库只放实现代码，需求文档在小组仓库 `gitee-99996666/docs/电商系统需求文档/`。

## 技术栈

- 前端：Vue 3 + TypeScript + Vite + Pinia + Vue Router + Element Plus
- 后端：Spring Boot 3.5 + Spring Security + Spring Data JPA + Validation
- 数据库：开发用 H2（文件模式），交付用 MySQL 9.6
- 部署：前端构建进后端静态目录，同源 `java -jar` 启动

## 目录

```text
backend/   Spring Boot 后端（Maven Wrapper 已生成）
frontend/  Vue 3 前端
db/        MySQL schema / seed（随 M1 数据模型补充）
deploy/    开发启动脚本
docs/      API 契约、状态机说明、M0 截图
```

## 本地启动（M0）

### 后端

```bash
cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

默认 `dev` profile，使用 `backend/data/ecdb` 的 H2 文件库，端口 8080。

### 前端

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。Vite 会把 `/api` 代理到 `localhost:8080`。

### M0 验收

```bash
cd backend
./mvnw test                   # 11 个测试：登录/RBAC 5 + 状态机 6

cd ../frontend
npm run build
npm run smoke:m0              # 需后端和前端 dev server 都在运行
```

截图在 `docs/m0/`：登录页 + 消费者/商家/管理员工作台。

## 演示账号（M0 种子）

| 角色 | 用户名 | 密码 |
|---|---|---|
| 消费者 | `consumer` | `Consumer@123` |
| 商家 | `merchant` | `Merchant@123` |
| 管理员 | `admin` | `Admin@123` |

> 仅用于课程演示，禁止用于真实环境。

## 当前进度

- [x] M0 初始化：仓库、前后端骨架
- [x] M0 登录 / RBAC / 状态机 / 种子数据
- [x] M0 构建与浏览器验收（三角色登录、跨角色跳转被拦截）
- [ ] M1 购物主链路
- [ ] M2 三种售后
- [ ] M3 评价治理与两端后台
- [ ] M4 非功能与验收
- [ ] M5 演示与交付

## 数据库说明

M0 使用 H2 文件库，JPA `ddl-auto=update` 自动建表，启动时 `DataInitializer` 写入三个演示账号。

MySQL 配置在 `backend/src/main/resources/application-mysql.yml`，通过 `--spring.profiles.active=mysql` 启用；等建库账号确定后补充 `db/schema.sql` 与 `db/seed.sql`，并改为 `ddl-auto=validate`。

## 需求文档口径

- 订单 7 状态：待支付、待发货、待收货、已完成、售后中、已退款、已取消
- 售后 8 状态：待商家审核、待买家退货、待商家收货、待商家补发、退款中、售后完成、已拒绝、已关闭
- 售后 3 类型：仅退款、退货退款、换货
- 不做：真实支付/物流、多商家、优惠券、积分、客服、直播、移动端 App、评价图片、追评、商家申诉
