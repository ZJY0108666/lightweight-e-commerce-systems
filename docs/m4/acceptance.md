# M4 非功能与验收记录

> 日期：2026-10-29 ｜ 环境：Java 21.0.10、Node 24.17.0、MySQL 9.6.0、Edge 156.0.4314.50（Chromium）、Chrome 156.0.8078.74
> 验收口径：SRS V1.0 第 4 章 NFR-EC-001—007、第 6 章 AC-EC-N1—N5；PRD 2.5 权限矩阵。

## 1. AC-EC-N1 性能与并发

### 1.1 50 并发实测（`npm run concurrency`，MySQL 8081）

| 场景 | 请求数 | 成功/预期失败 | p50 | p95 | 最大 | 错误 |
|---|---:|---:|---:|---:|---:|---:|
| 公开商品列表/详情读 | 50 | 50 / 0 | 65ms | **135ms** | 140ms | 0 |
| 创建订单写 | 50 | 50 / 0 | 327ms | **352ms** | 353ms | 0 |
| 并发支付写（库存 10） | 50 | 10 / 40（库存不足） | 248ms | **250ms** | 250ms | 0 个非预期错误 |

- 读 p95 **135ms ≤ 2s**；写 p95 **352ms / 250ms ≤ 3s**。
- 防超卖：初始库存 10，50 个并发支付只有 **10** 个成功，40 个返回 400「库存不足」；最终库存 **0**，不为负。
- 原始结果：`docs/m4/concurrency-results.json`；脚本：`frontend/e2e/concurrency.mjs`（默认 50 并发，可用 `EC_CONCURRENCY` 调整）。
- 说明：并发测试会注册 50 个临时消费者并创建订单；演示前用 `deploy\reset-demo-mysql.bat` 重置。

### 1.2 首屏与页面加载（`npm run layout:check`）

- 28 个页面/视口组合，Edge 实测登录后加载：p95 **205ms**、最大 **213ms**；Chrome 实测 p95 **191ms**、最大 **252ms**（均 ≤2.5s 首屏要求）。
- 控制台错误 **0**。
- 原始结果：`docs/m4/layout-results.json`。

## 2. AC-EC-N2 安全与隐私

- RBAC 与数据范围：`M4RbacIntegrationTest` 5 个测试 + M3 已有 9 个后台/评价测试全过：
  - 游客：只能看公开商品/评价；购物车、订单、商家、管理端返回 401。
  - 消费者：本人购物车/地址/订单/售后/消息；访问商家/管理端 403；看他人订单/售后/评价 404。
  - 商家：本店商品/订单/售后/评价/概览；消费者动作 403，管理端 403；跨店订单/商品 404、不能发货。
  - 管理员：全量只读 + 治理接口；消费者/商家交易写接口 403；不存在的交易写接口 404/405；管理员账号不在禁用范围。
- 密码：BCrypt（哈希以 `$2` 开头），库中无明文密码。
- 会话：`server.servlet.session.timeout=30m`；禁用账号后下一次请求 401，会话立即失效。
- 评价昵称脱敏为「首字 + **」；不保存真实支付信息；演示数据全部虚构。
- 管理员不能修改订单金额/状态、售后状态、评价文字或评分：**对应接口不存在**（非前端隐藏）。

## 3. AC-EC-N3 可靠性与容错

- 超时任务：M1/M2 集成测试覆盖待支付取消、发货后自动确认、售后审核自动同意、退货超时关闭、商家收货自动确认、补发提醒；`POST /api/demo/timeouts/run` 可课堂手动触发。
- 失败重试：支付失败不扣库存，重试成功只扣一次（`M4IdempotencyIntegrationTest.failedPaymentDoesNotDeductAndRetryCanSucceed`）。
- 幂等：重复下单返回同一订单；重复支付不重复扣库存；重复售后/评价/回复/举报均 400。
- 状态机：订单 7 状态、售后 8 状态全组合测试（`StateMachineTest` 6 个测试）；终态无出口。
- 备份/恢复演练（MySQL）：

| 步骤 | 结果 |
|---|---|
| 备份旧 `ec_platform` | 16,010 B，0.08s |
| 恢复到临时库 | 0.25s；11 表、1 订单、8 商品一致 |
| M4 新库 | 18 表（M5.6 新增 `login_audits` 后 19 表，M6 新增菜单/订阅 3 表后共 22 表）；schema + seed 导入 0.45s + 0.07s |
| 恢复后清理 | 临时库已删除；旧库已被 M4 schema/seed 重置（备份保留在桌面） |

- 一键重置：`deploy\reset-demo-mysql.bat`（H2 仍用 `deploy\reset-demo.bat`）。

## 4. AC-EC-N4 兼容与易用

- 视口走查：**1366×768、1920×1080、375×812**；28 个页面组合全部 **横向溢出 0px**、控制台错误 0。
- 浏览器：**Edge 156** 与 **Chrome 156.0.8078.74** 均实测通过。
  - Chrome 走查结果：28 个页面/视口组合，横向溢出 **0**、控制台错误 **0**、加载 p95 **191ms**；记录 `docs/m4/layout-results-chrome.json`，截图 `docs/m4/chrome-*.png`。
  - Edge 结果保留在 `docs/m4/layout-results.json` 与 `docs/m4/msedge-*.png`。
- 购买主流程：登录 → 商品 → 加入购物车/立即购买 → 结算 → 支付，**5 步内**完成（≤6 步）。
- 空状态/加载/错误/危险确认：各列表有 `el-empty`、`v-loading`；取消订单、禁用账号、强制下架、隐藏评价、处理举报均有二次确认；错误提示包含原因。
- 响应式 375 宽下消费者端导航收起、商品/订单/消息页面无横向滚动；商家/管理端按 PRD 定位 PC，1366/1920 走查通过。

## 5. AC-EC-N5 可维护与合规

- 模块化：`auth/catalog/order/review/message/stock/audit/admin` 分域；统一异常处理、统一响应。
- 集中配置：`application.yml`/`application-dev.yml`/`application-mysql.yml`；MySQL 表结构由 `db/schema.sql` 管理，`ddl-auto=validate`。
- 文档：README、`docs/api.md` v0.4、`docs/state-machines.md`、`db/README.md`、`docs/m4/traceability.md`。
- 合规：商品图为自制 SVG；演示账号/地址/手机号均为虚构；不接真实支付/物流；不上传可执行文件；上传仅 JPG/PNG/WebP ≤2MB。
- 追踪：41 条 FR 全部映射到 UC、UI、测试/冒烟和截图。

## 6. MySQL 切库验收

- 表结构：18 张业务表（`users/shops/categories/spus/skus/favorites/cart_items/addresses/orders/order_items/payments/after_sales/reviews/review_replies/review_reports/messages/stock_logs/operation_logs`）；M5.6 新增 `login_audits`，M6 新增 `daily_menus/daily_menu_items/meal_subscriptions`，共 22 表。
- seed：3 个演示账号、1 个店铺、5 个分类、8 个商品、12 个 SKU、1 个默认地址；业务数据为空。
- `application-mysql.yml`：端口 8081、`ddl-auto=validate`；启动成功，`/api/health` 3 秒内 200。
- 全链路：MySQL 8081 上 `smoke:m1`、`smoke:m2`、`smoke:m3` 全部通过（购物→售后→评价/举报/后台）。
- 备份/恢复脚本：`deploy\backup-mysql.bat`、`deploy\restore-mysql.bat`；重置脚本：`deploy\reset-demo-mysql.bat`。

## 7. 复现命令

```bash
# MySQL（先启动 MySQL 服务；本地 application-local.yml 已配置）
deploy\reset-demo-mysql.bat          # 可选：重置演示数据
deploy\dev-backend-mysql.bat         # http://127.0.0.1:8081

# 前端（代理到 8081）
cd frontend
$env:EC_API_TARGET="http://127.0.0.1:8081"; npm run dev

# 验证
cd backend; ./mvnw test                              # 47 tests
cd frontend; npm run build
npm run smoke:m1; npm run smoke:m2; npm run smoke:m3
npm run concurrency
npm run layout:check
```

## 8. 结论与残余风险

- **M4 通过**：N1—N5 均有实测值；MySQL 全链路、备份恢复、RBAC、幂等、并发、响应式和追踪表完成。
- 残余风险：
  1. 网络「偶发跳延迟」属于无线链路/AP 侧历史问题，应用侧无法修复；演示前避免在局内改 Wi-Fi 高级属性。
  2. 课程截止时间/答辩形式仍未确认；M5 彩排需要按最终截止日期安排。
  3. 并发/冒烟会写入演示数据，正式演示前执行 `reset-demo-mysql.bat`。
