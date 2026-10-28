# 轻量级电商系统（课程 MVP）

单商家店铺演示版：消费者、商家、管理员三角色，覆盖浏览、购物车、下单、模拟支付、发货、收货、三种售后、评价、回复、举报与平台治理。

需求基线来自课程小组的 PRD / SRS / EC-SPEC。本仓库是实现代码仓库，需求文档在小组仓库 `gitee-99996666/docs/电商系统需求文档/`。

## 技术栈

- 前端：Vue 3 + TypeScript + Vite + Pinia + Vue Router + Element Plus
- 后端：Spring Boot 3.5 + Spring Security + Spring Data JPA + Validation
- 数据库：开发用 H2（文件模式），交付用 MySQL 9.6
- 部署：前端构建进后端静态目录，同源 `java -jar` 启动

## 目录

```text
backend/   Spring Boot 后端
frontend/  Vue 3 前端（含 e2e 冒烟脚本、自制商品 SVG）
db/        MySQL schema / seed（M4 交付前补齐）
deploy/    开发启动脚本
docs/      API 契约、状态机说明、M0/M1 截图
```

## 本地启动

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

## 演示账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 消费者 | `consumer` | `Consumer@123` |
| 商家 | `merchant` | `Merchant@123` |
| 管理员 | `admin` | `Admin@123` |

> 仅用于课程演示，禁止用于真实环境。消费者也可以从登录页自助注册。

## M1 已实现的购物闭环

- 消费者：注册/登录/退出、资料与密码、收货地址、首页/搜索/分类、商品详情/SKU、收藏、购物车、结算下单、模拟支付（成功/失败/重复支付幂等）、订单列表/详情、取消未支付、确认收货
- 商家：本店订单列表、订单详情、填写物流公司与单号发货
- 定时任务：待支付超时自动取消、发货后超时自动确认收货
- 游客可以浏览公开商品；加购/下单前要求登录
- 订单保存商品与地址快照；支付时才条件扣减库存

## M2 已实现的售后闭环

- 消费者：仅退款 / 退货退款 / 换货申请、撤销申请、填写退货物流、查看 8 个售后状态和进度
- 商家：本店售后列表、审核通过/拒绝、确认收到退货、换货补发（选择换出 SKU）、模拟退款完成
- 售后状态：待商家审核、待买家退货、待商家收货、待商家补发、退款中、售后完成、已拒绝、已关闭
- 超时任务：售后审核 48 小时自动同意、待买家退货 7 天自动关闭、商家收货 7 天自动确认、换货补发 48 小时提醒（dev 均缩短为 2—3 分钟）
- 库存：仅退款（待发货）和退货退款完成后回补；换货补发扣换出 SKU，退回原商品不自动回补
- 每笔订单最多一次售后；待收货期间不开放售后

## 验证

### 后端

```bash
cd backend
./mvnw test
```

当前：**29 个测试全过**（Auth 5 + M1 流程 9 + M2 售后 9 + 状态机 6）。

### 前端

```bash
cd frontend
npm run build
npm run smoke:m1
npm run smoke:m2
```

`smoke:m1` 需要后端和前端 dev server 都在运行，使用本机 Edge 无头模式跑完整链路：

1. 游客浏览商品，加购跳登录
2. 消费者登录 → 加购 → 结算 → 模拟支付成功
3. 商家登录 → 本店订单 → 发货
4. 消费者确认收货 → 订单完成
5. 消费者自助注册

`smoke:m2` 覆盖三种售后 UI：

1. 待发货仅退款：消费者申请 → 商家同意 → 模拟退款完成 → 订单已退款
2. 已完成退货退款：消费者申请 → 商家同意 → 消费者填退货物流 → 商家收货 → 退款完成
3. 换货：商家选择换出 SKU 并补发 → 售后完成

截图在 `docs/m1/`、`docs/m2/`。这些脚本会创建测试订单/售后，并可能清空演示消费者的购物车。

## 演示模式时间

`application-dev.yml` 把 M1 超时缩短，方便课堂演示：

| 规则 | 生产值 | dev 演示值 |
|---|---:|---:|
| 待支付自动取消 | 30 分钟 | 2 分钟 |
| 发货后自动确认收货 | 7 天 | 3 分钟 |
| 售后审核超时自动同意 | 48 小时 | 2 分钟 |
| 待买家退货超时关闭 | 7 天 | 3 分钟 |
| 商家收货超时自动确认 | 7 天 | 3 分钟 |
| 换货补发超时提醒 | 48 小时 | 2 分钟 |

生产值在 `application.yml`；扫描任务 `OrderTimeoutJob` / `AfterSaleTimeoutJob` 每 15 秒（dev）/ 30 秒（生产）执行一次。

课堂演示可让管理员调用 `POST /api/demo/timeouts/run` 手动触发一次扫描，不必现场等待。

## 当前进度

- [x] M0 初始化：仓库、前后端骨架
- [x] M0 登录 / RBAC / 状态机 / 种子数据
- [x] M0 构建与浏览器验收
- [x] M1 购物主链路（浏览、收藏、购物车、地址、下单、支付、发货、收货、超时、注册、个人中心）
- [x] M2 三种售后（仅退款 / 退货退款 / 换货，8 状态、超时、库存回补/扣减、两端页面）
- [ ] M3 评价治理与两端后台
- [ ] M4 非功能与验收
- [ ] M5 演示与交付

## 数据库说明

M0/M1 使用 H2 文件库，JPA `ddl-auto=update` 自动建表，启动时 `DataInitializer` 写入演示店铺、分类、8 个商品、演示账号和默认地址。

MySQL 配置在 `backend/src/main/resources/application-mysql.yml`，通过 `--spring.profiles.active=mysql` 启用；建号步骤和账号说明见 `db/README.md`。`ec_app` 是 MySQL 用户，需要在 MySQL 中创建，项目里不保存明文密码。本机若已按 `db/README.md` 配好 `application-local.yml`，可直接运行 `deploy\dev-backend-mysql.bat` 使用 MySQL。等建库账号确定后补充 `db/schema.sql` 与 `db/seed.sql`，并改为 `ddl-auto=validate`。

## 需求口径

- 订单 7 状态：待支付、待发货、待收货、已完成、售后中、已退款、已取消
- 售后 8 状态：待商家审核、待买家退货、待商家收货、待商家补发、退款中、售后完成、已拒绝、已关闭
- 售后 3 类型：仅退款、退货退款、换货
- 不做：真实支付/物流、多商家、优惠券、积分、客服、直播、移动端 App、评价图片、追评、商家申诉
