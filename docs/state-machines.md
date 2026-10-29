# 订单、售后与评价状态（M0/M1/M2/M3）

来源：EC-SPEC V1.1 第 4.4/4.5 节、PRD BR-EC-002/003/004/005/006。代码实现：

- `backend/src/main/java/com/ec/platform/state/OrderStateMachine.java`
- `backend/src/main/java/com/ec/platform/state/AfterSaleStateMachine.java`
- 全组合测试：`backend/src/test/java/com/ec/platform/state/StateMachineTest.java`
- M1 订单链路测试：`backend/src/test/java/com/ec/platform/order/M1FlowIntegrationTest.java`
- M1 超时任务：`backend/src/main/java/com/ec/platform/order/OrderTimeoutJob.java`
- M2 售后业务：`backend/src/main/java/com/ec/platform/order/AfterSaleService.java`
- M2 售后超时任务：`backend/src/main/java/com/ec/platform/order/AfterSaleTimeoutJob.java`
- M2 测试：`backend/src/test/java/com/ec/platform/order/M2AfterSaleIntegrationTest.java`
- M3 评价/举报：`backend/src/main/java/com/ec/platform/review/ReviewService.java`
- M3 评价/后台测试：`backend/src/test/java/com/ec/platform/m3/`

规则：业务代码不得直接 `setStatus`；所有状态变化必须经过状态机的 `assertTransition(from, to)`。

## 1. 订单状态（7）

| 状态 | 中文 | 可进入的下一状态 |
|---|---|---|
| `PENDING_PAYMENT` | 待支付 | 待发货、已取消 |
| `PENDING_SHIPMENT` | 待发货 | 待收货、售后中 |
| `PENDING_RECEIPT` | 待收货 | 已完成（不开放售后） |
| `COMPLETED` | 已完成 | 售后中（完成后 7 天内） |
| `AFTER_SALE` | 售后中 | 已退款、待发货、已完成 |
| `REFUNDED` | 已退款 | 终态 |
| `CANCELLED` | 已取消 | 终态 |

关键约束：
- 待支付 30 分钟未支付 → 已取消，未支付不扣库存。
- 支付成功才扣库存；下单只校验库存。
- 待收货期间不开放售后；确认收货后 7 天内才可申请。
- 已支付订单不能直接取消，只能走售后。
- 管理员不得直接修改订单金额或状态。

## 2. 售后单状态（8）

| 状态 | 中文 | 可进入的下一状态 |
|---|---|---|
| `PENDING_MERCHANT_REVIEW` | 待商家审核 | 待买家退货、退款中、已拒绝、已关闭 |
| `PENDING_BUYER_RETURN` | 待买家退货 | 待商家收货、已关闭 |
| `PENDING_MERCHANT_RECEIPT` | 待商家收货 | 退款中、待商家补发 |
| `PENDING_RESHIP` | 待商家补发 | 售后完成 |
| `REFUNDING` | 退款中 | 售后完成 |
| `COMPLETED` | 售后完成 | 终态 |
| `REJECTED` | 已拒绝 | 终态 |
| `CLOSED` | 已关闭 | 终态 |

关键约束：
- 仅退款：待商家审核同意后进入退款中，不能直接售后完成。
- 退货退款 / 换货：同意后先进入待买家退货。
- 待买家退货 7 天未填物流 → 已关闭。
- 商家收货 7 天未确认 → 自动确认（退货退款→退款中；换货→待商家补发）。
- 售后审核 48 小时未处理 → 自动同意。
- 换货补发超过 48 小时 → 站内消息提醒。

## 3. 售后类型与库存

| 类型 | 可申请时机 | 是否寄回 | 完成后订单 | 库存 |
|---|---|---|---|---|
| 仅退款 | 待发货；已完成 7 天内 | 否 | 已退款 | 待发货回补；已完成不回补 |
| 退货退款 | 已完成 7 天内 | 是 | 已退款 | 商家确认收货后回补 |
| 换货 | 已完成 7 天内 | 是 | 已完成 | 补发时扣换出 SKU；退回不自动回补 |

其他规则：
- 整单售后，不支持按订单明细分别发起。
- 每笔订单最多一次售后；已拒绝/已关闭后不能再次发起。
- 售后完成后回到原订单状态：退款类→已退款；换货→已完成；被拒绝/关闭→申请前状态。

## 4. 超时/自动任务

| 规则 | 生产值 | 演示模式 | 状态 |
|---|---:|---:|---|
| 待支付自动取消 | 30 分钟 | 2 分钟 | **M1 已实现** |
| 发货后自动确认收货 | 7 天 | 3 分钟 | **M1 已实现** |
| 售后审核超时自动同意 | 48 小时 | 2 分钟 | **M2 已实现** |
| 待买家退货超时关闭 | 7 天 | 3 分钟 | **M2 已实现** |
| 商家收货超时自动确认 | 7 天 | 3 分钟 | **M2 已实现** |
| 换货补发超时提醒 | 48 小时 | 2 分钟 | **M2/M3 已实现**（站内消息提醒商家） |

M1/M2 实现说明：

- `OrderTimeoutJob` 与 `AfterSaleTimeoutJob` 每 15 秒（dev）/ 30 秒（生产）扫描一次
- 待支付超时：`OrderService.cancelExpiredOrders`
- 发货后超时：`OrderService.autoConfirmExpiredOrders`
- 售后审核/退货/收货/补发提醒：`AfterSaleService` 的四个超时方法
- 生产值在 `application.yml`，dev 演示值在 `application-dev.yml` / `application-local.yml`
- 集成测试会把截止时间改到过去，直接验证超时规则
- 管理员可调用 `POST /api/demo/timeouts/run` 手动触发订单超时扫描（课堂演示用）

M2 库存落地：

- 待发货仅退款完成：回补订单明细库存
- 已完成仅退款完成：不回补（商品由消费者保留）
- 退货退款商家确认收货后退款完成：回补库存
- 换货补发：扣换出 SKU 库存；退回原商品不自动回补
- 售后拒绝/关闭：订单回到申请前状态，库存不变

## 5. 评价与举报（M3）

评价不是订单状态机的状态，不改订单/售后状态；它是订单完成后独立的业务记录。

规则：

- 仅 `COMPLETED` 订单可评价；`REFUNDED`、`AFTER_SALE`、待收货/待发货不可评价
- 评价窗口：订单完成后 30 天；换货完成的，自换货完成时间起重新计算 30 天
- 每条订单明细只能评价一次（`reviews.order_item_id` 唯一；订单明细 `reviewed` 标记兜底）
- 评分 1—5 星，文字 1—500 字；不做图片、追评
- 商家每条评价只能回复一次；不能删除/修改/隐藏评价
- 消费者每人对每条评价只能举报一次，不能举报自己；举报不立即隐藏
- 管理员可直接隐藏评价，或处理举报时隐藏/驳回；隐藏为终态，本期不恢复
- 隐藏评价：前台不展示、不参与平均分；商家不能回复；同时处理该评价所有待处理举报
- 举报状态 3 个：`PENDING` 待处理、`HIDDEN` 已隐藏评价、`REJECTED` 已驳回
- 隐藏评价与处理举报写入操作日志；处理结果通过站内消息通知举报人

另有 2 个业务窗口不是定时任务：完成后 7 天售后窗口、完成后 30 天评价窗口。
