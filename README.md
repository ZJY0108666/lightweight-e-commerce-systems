# 轻量级电商系统（课程 MVP）

单商家店铺演示版：消费者、商家、管理员三角色，覆盖浏览、购物车、下单、模拟支付、发货、收货、三种售后、评价、回复、举报与平台治理。

需求基线来自课程小组的 PRD / SRS / EC-SPEC。本仓库是实现代码仓库，需求文档在小组仓库 `gitee-99996666/docs/电商系统需求文档/`。

## 产品预览

| 消费者首页 | 商品详情 |
| --- | --- |
| ![消费者首页](docs/m1/home.png) | ![商品详情](docs/m1/product.png) |
| 购物车与结算 | 订单完成 |
| ![购物车](docs/m1/cart.png) | ![订单完成](docs/m1/order-completed.png) |
| 商家后台 | 管理后台 |
| ![商家后台](docs/m3/merchant-products.png) | ![管理后台](docs/m3/admin-dashboard.png) |
| 售后处理 | 商品评价 |
| ![售后处理](docs/m2/merchant-after-sales.png) | ![商品评价](docs/m3/review-dialog.png) |

更多截图见 `docs/m1`、`docs/m2`、`docs/m3`。

## 下载即用（免安装，推荐给浏览者）

无需安装 Java / MySQL / Node，也不需要联网：

1. 打开 [发行版页面](https://gitee.com/zjy20060108/lightweight-e-commerce-systems/releases)
2. 下载 `电商系统_Gitee下载版.zip`（约 90MB）
3. 解压到桌面或 D 盘，双击 `启动演示.bat`
4. 浏览器访问 <http://127.0.0.1:8090/>

演示账号：`consumer / Consumer@123`、`merchant / Merchant@123`、`admin / Admin@123`。

> 这是本地离线演示版：每个人在本机运行一份，数据互不相通；Gitee 本身不运行系统。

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
docs/      API 契约、状态机说明、M0—M4 截图与验收/追踪表
```

## 一键演示（推荐）

Windows 下直接双击项目根目录的 `start.bat`：

1. 检查/启动 Windows 服务 `MySQL`
2. 启动后端 http://127.0.0.1:8081（MySQL profile，`ddl-auto=validate`）
3. 启动前端 http://127.0.0.1:5173（Vite 代理到 8081）
4. 等待两端就绪后自动打开浏览器

演示账号：`consumer / Consumer@123`、`merchant / Merchant@123`、`admin / Admin@123`。

```bat
start.bat                  :: 一键启动
stop.bat                   :: 停止后端/前端（保留 MySQL 服务）
deploy\reset-demo-mysql.bat :: 重置演示数据（需要 MySQL root 密码）
```

首次启动前请确认 `backend\src\main\resources\application-local.yml` 存在并填好 `ec_app` 密码；若 MySQL 服务未启动且 `start.bat` 无权限启动，请右键“以管理员身份运行”。

演示讲稿：`docs/m5/demo-script.md`（15—20 分钟）；彩排记录：`docs/m5/rehearsals.md`；离线截图兜底：`docs/m5/offline.html`。

## 本地启动（开发模式）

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

## M3 已实现的评价治理与两端后台

- 消费者：已完成订单逐明细评价（1—5 星 + 文字，30 天窗口、每明细一次、换货完成重新计时）、商品页查看评价与商家回复、举报他人已发布评价、站内消息（未读/已读/全部已读）
- 商家：店铺信息维护、SPU/SKU 新增编辑、上下架、主图上传、库存调整与变更记录、本店评价回复、经营概览、站内消息
- 管理员：消费者/商家账号禁用/恢复、创建商家账号、一级分类维护、商品强制下架/恢复、全量订单/售后只读查看、全量评价隐藏、举报处理、平台数据概览、操作日志（Should）
- 评价规则：隐藏评价不展示、不计入平均分、本期不恢复；商家不能删除/修改评价；每条评价只能回复一次
- 举报规则：不能举报自己、每人每条一次、举报不立即隐藏；管理员处理时隐藏评价或驳回举报，并通知举报人
- 治理留痕：禁用/恢复账号、创建商家、分类维护、商品强制下架/恢复、隐藏评价、处理举报均写操作日志
- 禁用账号对已登录会话立即生效（`AccountStatusFilter`）

## M4 已完成的非功能与验收

- **MySQL 切库**：`db/schema.sql` + `db/seed.sql`（22 表、干净演示数据；M5.6 新增 `login_audits`，M6 新增菜单/订阅 3 表）；`application-mysql.yml` 固定 8081、`ddl-auto=validate`；MySQL 8081 上 m1/m2/m3 三条 UI 冒烟全部通过
- **RBAC 与数据范围**：消费者本人、商家本店、管理员全量只读+治理；跨用户/跨店 404，管理员交易写接口 403/不存在
- **幂等/并发**：重复下单/支付/售后/评价/回复/举报有测试；50 并发实测读 p95 **135ms**、写 p95 **352ms / 250ms**，库存 10 只成功 10 笔、最终 0 不为负
- **响应式**：28 个页面组合走查 1366×768 / 1920×1080 / 375×812，横向溢出 0，控制台错误 0，首屏 p95 **205ms**
- **可靠性与备份**：超时任务、支付失败重试、状态机终态测试；MySQL 备份 0.08s / 恢复 0.25s 演练通过
- **追踪与验收**：`docs/m4/traceability.md`（41 FR 全覆盖）、`docs/m4/acceptance.md`（AC-EC-N1—N5 实测值）
- 浏览器覆盖：Edge 156 + Chrome 156.0.8078.74 均实测 28 个页面/视口，0 溢出、0 控制台错误；Chrome 结果在 `docs/m4/layout-results-chrome.json`

## 验证

### 后端

```bash
cd backend
./mvnw test
```

当前：**47 个测试全过**（Auth 5 + M1 流程 9 + M2 售后 9 + M3 评价/后台 9 + M4 RBAC/幂等 9 + 状态机 6）。

### 前端

```bash
cd frontend
npm run build
npm run smoke:m1
npm run smoke:m2
npm run smoke:m3
npm run concurrency       # 50 并发读写/防超卖，结果 docs/m4/concurrency-results.json
npm run layout:check      # 1366/1920/375 响应式走查，结果 docs/m4/layout-results.json
```

`smoke:m1` 需要后端和前端 dev server 都在运行，默认使用本机 Edge 无头模式跑完整链路（Chrome 走查见 `layout:check`）：

1. 游客浏览商品，加购跳登录
2. 消费者登录 → 加购 → 结算 → 模拟支付成功
3. 商家登录 → 本店订单 → 发货
4. 消费者确认收货 → 订单完成
5. 消费者自助注册

`smoke:m2` 覆盖三种售后 UI：

1. 待发货仅退款：消费者申请 → 商家同意 → 模拟退款完成 → 订单已退款
2. 已完成退货退款：消费者申请 → 商家同意 → 消费者填退货物流 → 商家收货 → 退款完成
3. 换货：商家选择换出 SKU 并补发 → 售后完成

`smoke:m3` 覆盖 M3 评价治理与后台 UI：

1. 消费者评价已完成订单 → 商品页展示评价 → 商家回复
2. 第二个消费者举报评价 → 管理员处理举报并隐藏评价 → 商品页不再展示 → 举报人收到站内消息
3. 管理员禁用/恢复账号、新增分类、查看全量订单/售后、平台数据与操作日志
4. 商家新增商品 → 调整库存（写变更记录）→ 查看消息中心

截图在 `docs/m1/`、`docs/m2/`、`docs/m3/`。这些脚本会创建测试订单/售后/评价/商品，并可能清空演示消费者的购物车。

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

## M5 已完成的演示与交付

- `start.bat` 一键启动（MySQL + 后端 8081 + 前端 5173 + 浏览器）、`stop.bat` 停止
- 15—20 分钟三端演示脚本 `docs/m5/demo-script.md`
- 两次干净数据彩排：启动 11/13 秒，全流程 37/38 秒，21 个 OK/轮，记录在 `docs/m5/rehearsals.md`
- 离线截图兜底 `docs/m5/offline.html`（直接双击打开）
- 交付包：`docs/m5` 与 Gitee tag `m5`；源码包由 `git archive` 生成（不含本地密码/依赖/构建产物）

## 当前进度

- [x] M0 初始化：仓库、前后端骨架
- [x] M0 登录 / RBAC / 状态机 / 种子数据
- [x] M0 构建与浏览器验收
- [x] M1 购物主链路（浏览、收藏、购物车、地址、下单、支付、发货、收货、超时、注册、个人中心）
- [x] M2 三种售后（仅退款 / 退货退款 / 换货，8 状态、超时、库存回补/扣减、两端页面）
- [x] M3 评价治理与两端后台（评价/回复/举报/消息、商品/库存、管理端治理、操作日志）
- [x] M4 非功能与验收（MySQL/validate、RBAC、幂等并发、响应式、备份恢复、追踪表）
- [x] M5 演示与交付（一键启动、演示脚本、两次彩排、离线兜底、提交打包）
- [x] M5.4 体验补强（登录过期跳转、支付倒计时、商家/管理员改密、库存筛选、未读徽标、日志筛选导出）
- [x] M5.5 批次 B（商家经营概览、订单/售后筛选、我的评价、商品价格/有货筛选、管理员重置密码）
- [x] M5.6 批次 C（登录锁定/审计、会话失效、平台趋势、前端拆包、CI、Docker Compose、OpenAPI、Vitest）
- [x] M6 产品化 MVP（今日菜单限量/截单、营养与目标筛选、午餐订阅、AI 店长、顾客分层提醒）

## M5.4 体验补强（2026-10-31）

- 登录会话过期时，任一业务请求返回 401 会清理当前页并跳转登录页，登录后可回到原页面。
- 支付页显示实时剩余时间；超过支付截止时间后禁用支付按钮并提示订单即将取消。
- 商家端、管理端头像菜单增加“修改密码”；消费者原有的个人中心改密保持不变。
- 商家库存页支持“低库存（1—5）”“已售罄”筛选；后端 `/api/merchant/inventory` 增加 `stockState` 参数。
- 商家导航的“消息”显示未读数徽标，进入消息页后可标记已读。
- 管理端操作日志支持按动作 + 日期范围筛选，并可按当前筛选导出 UTF-8 CSV（带 BOM，Excel 可直接打开）。
- 新增 RBAC/日志导出测试后，后端测试共 50 项。

## M5.5 批次 B（2026-10-31）

- 商家端新增独立“经营概览”工作台，登录商家端默认进入；汇总成交金额、订单、进行中售后、评价/待回复、低库存与售罄 SKU，并提供订单/售后/库存/评价快捷入口。
- 商家订单、售后支持按订单号/收货人/手机号/售后原因关键字与日期范围筛选。
- 消费者“我的订单”支持订单号/收货人关键字与日期范围筛选。
- 消费者个人中心新增“我的评价”标签页，展示评分、内容、商家回复与平台隐藏原因，可跳转商品或订单。
- 商品列表支持最低/最高价（按最低规格价）与“仅看有货”筛选。
- 管理端账号管理支持重置消费者/商家密码，操作写入日志；日志动作筛选新增“重置密码”。
- 新增批次 B 集成测试后，后端测试共 54 项。

## M5.6 批次 C（2026-10-31）

- 登录安全：同一用户名连续失败 5 次锁定 5 分钟；登录成功/失败均写入 `login_audits`，管理端“数据 / 日志”可按账号、结果、日期筛选查看。
- 密码策略统一为 8—30 位且必须同时包含字母和数字（注册、改密、创建商家、管理员重置）。
- 会话安全：修改密码或管理员重置密码后，目标账号已有会话在下一次请求时立即 `401`，前端统一回到登录页。
- 平台趋势：管理端新增近 7 天（可自定义，最多 90 天）逐日订单/成交/新增用户/售后趋势与热销商品 TOP5。
- 前端拆包：`element-plus`、`vue` 全家桶、`axios` 拆为独立缓存 chunk，业务入口从约 878KB 降到约 13KB。
- OpenAPI：启动后端后访问 `http://127.0.0.1:8081/swagger-ui/index.html` 查看 Swagger UI，JSON 契约为 `/v3/api-docs`。
- 前端单测：Vitest 覆盖密码策略与角色首页路由，共 9 项。
- CI：`.github/workflows/ci.yml` 跑后端测试 + 前端构建/单测；本地等价脚本 `scripts/verify-local.sh`。
- Docker Compose：`docker-compose.yml` 起 MySQL 8.4 + 后端 + Nginx 前端，首次启动自动导入 schema/seed。
- 后端测试共 59 项。
- 未纳入本批：Flyway（继续以 `db/schema.sql` 为唯一建表来源，避免与现有演示库迁移路径冲突）。

### Docker Compose 一键部署（可选）

```bash
cp .env.example .env          # 按需修改数据库密码
docker compose up -d --build
# 浏览器访问 http://127.0.0.1:8091/
```

后端 API 在 `http://127.0.0.1:8081`，MySQL 映射到宿主机 `3307`。首次启动 MySQL 会执行 `db/schema.sql` + `db/seed.sql`；需要重置演示数据时执行 `docker compose down -v && docker compose up -d`。

## M6 产品化 MVP（2026-10-31）

从“课程电商”向“独立轻食小店经营系统”推进的一版 MVP：

- **今日菜单**：商家每天选择 6—8 款在售商品、设置份数/截单时间/自提说明并发布；消费者首页与 `/shop/menu` 显示剩余份数、截单倒计时和营养标签；支付成功时原子扣减菜单份数，售罄后禁止继续下单。
- **营养与目标**：SPU 增加热量、蛋白质、碳水、脂肪、过敏原、饮食标签（高蛋白/低卡/素食/无麸质/无乳制品）与目标标签（减脂/增肌/均衡）；商品列表可按目标/饮食筛选，详情页展示营养卡，商家编辑页可维护。
- **午餐订阅（预约自提 MVP）**：消费者从今日菜单订阅商品、取餐日、自提时段与份数；可暂停/恢复/取消；商家“订阅备餐”按日期汇总总份数、分时段和分商品备餐量。当前为预约制、线下结算，不自动扣款。
- **AI 店长**：基于订单、菜单、库存、评价生成经营简报、备货建议、热销 TOP5、低分评价优先回复和今日菜单海报文案；可对评价生成回复草稿。未配置大模型时使用规则洞察；设置 `EC_AI_ENABLED=true`、`EC_AI_API_KEY`、`EC_AI_BASE_URL`、`EC_AI_MODEL` 后调用 OpenAI 兼容接口润色。
- **顾客运营**：按订单自动分新客/常客/沉睡客/高价值，支持选择顾客或一键唤醒沉睡客，发送站内“今日菜单已更新”提醒。
- 新增后端集成测试后，后端测试共 **63 项**；前端 Vitest 共 **15 项**；`smoke:m1/m2/m3` 全过。

### AI 店长配置（可选）

```bash
# 例：DeepSeek / 其他 OpenAI 兼容服务
EC_AI_ENABLED=true
EC_AI_API_KEY=your-key
EC_AI_BASE_URL=https://api.deepseek.com
EC_AI_MODEL=deepseek-chat
```

不配置也能使用规则版经营简报、备货建议和回复模板；不会把密钥暴露到前端。

## 数据库说明

开发默认 H2 文件库（`backend/data/ecdb`），JPA `ddl-auto=update` 自动建表，`DataInitializer` 写入演示店铺、分类、8 个商品、演示账号和默认地址。

**M4 起 MySQL 为验收库**：`db/schema.sql` 管 22 张表（18 张业务表 + `login_audits` + 今日菜单 2 表 + 午餐订阅表），`db/seed.sql` 管干净演示数据；`application-mysql.yml` 与 `application-local.yml` 均为 `ddl-auto=validate`，端口 8081。建号与导入步骤见 `db/README.md`。

```bat
deploy\reset-demo-mysql.bat     :: schema + seed（root 密码提示）
deploy\dev-backend-mysql.bat    :: 启动 8081 MySQL 后端
deploy\backup-mysql.bat         :: 备份到 backups/
deploy\restore-mysql.bat backups\xxx.sql
```

MySQL 8081 实测：schema 22 表、seed 3 用户/8 商品/12 SKU/今日菜单 6 款；`smoke:m1/m2/m3` 全通过；备份 16,010B/0.08s，恢复 0.25s。详见 `docs/m4/acceptance.md`。

## 需求口径

- 订单 7 状态：待支付、待发货、待收货、已完成、售后中、已退款、已取消
- 售后 8 状态：待商家审核、待买家退货、待商家收货、待商家补发、退款中、售后完成、已拒绝、已关闭
- 售后 3 类型：仅退款、退货退款、换货
- 不做：真实支付/物流、多商家、优惠券、积分、客服、直播、移动端 App、评价图片、追评、商家申诉
