# 轻量级多店轻食电商平台（Lightweight E-Commerce Systems）

基于 **Vue 3 + TypeScript + Element Plus + Pinia + ECharts** 与 **Spring Boot 3.5 + Spring Security + Spring Data JPA + H2 / MySQL 8.4** 构建的多店铺轻食点餐、健康营养搭配与商家运营管理系统，覆盖**消费者端、商家端、平台管理端**完整闭环。

## 快速体验入口

| 体验方式 | 说明与入口 |
|---|---|
| **在线演示（Render 单容器）** | 待部署后更新链接：`https://<your-render-service>.onrender.com`（代码仓库已内置 [`Dockerfile.demo`](Dockerfile.demo) 与 [`render.yaml`](render.yaml)，可在 Render 一键连接 GitHub 部署） |
| **Windows 零依赖离线包（GitHub Releases）** | 前往仓库 **Releases** 下载 `lightweight-ecommerce-windows-offline.zip`（内置精简 JRE 21 + 打包前端的 `app.jar`，无需安装 Java / Node / MySQL），解压后双击 `启动系统.bat` 即可打开 `http://localhost:8080` |
| **本地源码一键开发（H2 内存/文件库）** | 仅需本机已安装 JDK 21 与 Node 20+：双击根目录 [`start-dev.bat`](start-dev.bat)，自动拉起后端（`8080`）与前端（`5173`）并打开浏览器 |
| **Docker Compose 全栈部署（MySQL 8.4）** | `cp .env.example .env && docker compose up -d --build`，启动后访问 `http://127.0.0.1:8091/` |
| **本地 MySQL 一键演示启动** | 配置 `backend/src/main/resources/application-local.yml` 后双击 [`start.bat`](start.bat)（停止使用 [`stop.bat`](stop.bat)） |

## 默认演示账号与默认店铺

> 所有默认环境（`dev` / `demo` / `seed.sql`）启动后自动初始化以下 4 个账号与 2 家店铺（仅用于演示，禁止用于生产）：

| 角色 | 用户名 | 密码 | 说明 |
|---|---|---|---|
| 消费者 | `consumer` | `Consumer@123` | 可逛双店、加购、结算、评价晒图、健康档案与午餐订阅 |
| 商家（1 号店） | `merchant` | `Merchant@123` | 管理 **轻食小铺**（默认 12 道轻食，今日菜单 10 道） |
| 商家（2 号店） | `merchant2` | `Merchant@123` | 管理 **暖谷食堂**（默认 10 道轻食，今日菜单 8 道） |
| 平台管理员 | `admin` | `Admin@123` | 全平台账号/店铺治理、订单售后只读监控、趋势看板与日志审计 |

## 核心系统特性

### 1. 消费端体验闭环与 4 层有机视觉设计
- **4 层视觉设计系统**：全站基于 `--surface-canvas` / `--surface-tint` / `--surface-card` / `--surface-glass`、品牌墨绿柔和阴影、衬线大标题（`--font-serif`）与等宽数字（`.tabular-nums`）构建“有机轻食杂志感”，搭配毛玻璃吸顶导航、`SafeImage` 容错兜底与柔和骨架屏。
- **快捷加购与毛玻璃迷你购物车抽屉**：商品卡片支持圆形 `+` 按钮一键加购（多规格自动弹 `QuickAddDialog` 选配）；顶栏购物车唤出右侧 `MiniCartDrawer`，按店铺分组实时调整数量并汇总本单总价与预估总热量。
- **健康档案联动与过敏原预警**：个人中心维护身高/体重/目标/过敏原/饮食偏好；全站菜品卡片实时展示“契合你的目标”墨绿徽章或“含过敏原”暖红警示标，加购过敏原菜品前弹二次确认。
- **跨店全局搜索与营养快捷筛选**：在店铺广场顶栏直接跨店检索所有在售菜品；商品列表提供“低卡 `< 500 kcal`”“高蛋白 `≥ 25g`”“减脂优选”“仅看有货”等快捷筛选胶囊。
- **今日菜单倒计时与营养计划**：每日限量菜单页展示每秒刷新的截单倒计时与剩余份数警示进度条；支持 7 天午餐营养计划与按星期/自提时段计费预估的午餐订阅闭环。
- **一键“再来一单”与履约时间轴**：订单列表/详情支持并发校验库存一键复购并展开迷你购物车；订单详情提供清晰横向履约步骤条与完整 8 状态售后维权链路。

### 2. AI 营养师与商家 / 管理端工作台
- **AI 营养师意图推荐与换一批轮换**：解析“饮品 / 汤 / 沙拉 / 高蛋白 / 低卡 / 素食 / 不要xx”等提问意图，支持 `excludeSpuIds` 避重换组；菜单候选不足时自动从同店在售库存补充。开启 `EC_AI_ENABLED=true` 可接 OpenAI 兼容大模型润色，并由 `AiRateLimiter` 做用户级滑动窗口限流。
- **商家备餐、取餐核销与 SaaS 看板**：商家端支持按日期汇总备餐与截单锁定、6 位取餐码快速核销、顶栏/侧栏 60 秒待处理订单轮询徽标，以及按需引入 ECharts 渲染的订单分布环形图与库存预警条。
- **管理端 SQL 趋势聚合**：支持近 7–90 天平台订单量、成交额、新增用户、售后量与热销 TOP5 的数据库端 SQL 聚合分析及品牌三色系组合图表。

### 3. 工程质量、并发安全与自动化测试
- **事务与并发加固**：扣库存与自提时段容量校验使用 `PESSIMISTIC_WRITE` 悲观锁并按 `skuId` / `(Order -> AfterSale)` 统一加锁顺序；定时超时任务逐条 `REQUIRES_NEW` 独立事务隔离；外部 AI HTTP 调用移出数据库只读事务；图片上传校验真实文件头与 `ImageIO` 解码。
- **全量自动化测试（共 152 条）**：
  - 后端：**116 条** JUnit 5 / SpringBootTest 集成与单元测试（覆盖主链路、M9 多店隔离、M10 健康晒图、P1—P3.1 备餐/核销、并发超卖、AI 限流、营养师意图与轮换）。
  - 前端：**36 条** Vitest 单元测试（覆盖密码策略、路由角色、Auth/Cart/Health Store、健康档案匹配算法等）+ ESLint 0 Error/Warning 校验 + Vite 独立 `chart-vendor` 分包构建。

## 技术栈

| 层级 | 技术选型 |
|---|---|
| 前端 | Vue 3.5 + TypeScript + Vite 8 + Pinia + Vue Router + Element Plus（按需引入）+ ECharts（按需引入）+ PWA |
| 后端 | Spring Boot 3.5 + Spring Security + Spring Data JPA + Validation + OpenAPI (`springdoc`) |
| 数据库 | 开发 / 在线演示 / 离线包：H2（MySQL 兼容文件模式）；生产部署：MySQL 8.4 |
| 容器与自动化 | Docker / Docker Compose + Render Blueprint + GitHub Actions（CI & Windows 离线包自动发布） |

## 目录结构

```text
lightweight-e-commerce-systems/
├── backend/                     # Spring Boot 后端源码与 116 项测试
│   └── src/main/resources/
│       ├── application.yml      # 基础配置（默认 dev）
│       ├── application-dev.yml  # 本地开发 H2 配置
│       ├── application-demo.yml # Render 单容器 / Windows 离线包配置
│       └── application-mysql.yml# 生产 MySQL 配置（ddl-auto=validate）
├── frontend/                    # Vue 3 + TypeScript 前端源码与 36 项单测
├── db/                          # schema.sql、seed.sql 及 M9—P5 增量迁移脚本
├── deploy/                      # MySQL 演示启停/重置/备份脚本
├── scripts/                     # build-offline-package.ps1（Windows 零依赖打包）
├── docs/                        # 需求/设计/验收/截图与演练文档
├── .github/workflows/           # ci.yml（全量测试+Lint）与 release-offline.yml（自动发版）
├── Dockerfile.demo              # Render 单容器多阶段构建文件
├── render.yaml                  # Render Blueprint 部署配置
├── docker-compose.yml           # MySQL 8.4 + 后端 + Nginx 前端容器编排
├── start-dev.bat                # Windows 本地源码一键开发启动（H2）
├── start.bat / stop.bat         # Windows 本地 MySQL 演示启停
└── 代码地图.md                   # 30 秒代码与文件定位索引
```

## 验证命令

### 后端全量测试（116 项）

```bash
cd backend
./mvnw test          # Windows: .\mvnw.cmd test
```

### 前端 Lint、单测与生产构建（36 项）

```bash
cd frontend
npm ci
npm run lint
npm run test:unit
npm run build
```

### 本地打包 Windows 零依赖离线版

```powershell
# 需本机已安装 JDK 21（含 jlink）与 Node 20+
powershell -ExecutionPolicy Bypass -File scripts/build-offline-package.ps1
# 产物输出至 dist/lightweight-ecommerce-windows-offline.zip
```
