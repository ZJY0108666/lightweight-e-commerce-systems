# M4 追踪表：FR → UC → UI → 测试/冒烟 → 证据

> 基线：SRS V1.0 表 3-5/6.5、PRD V1.0 第 2.5 节。所有 41 条 FR（39 Must + 2 Should）均有实现入口与至少一项自动化或 UI 冒烟证据。

| FR | UC | UI | 自动化/冒烟证据 | 截图/结果 | 验收 |
|---|---|---|---|---|---|
| FR-EC-001 | UC-EC-001 | UI-EC-001 | AuthIntegrationTest.allThreeRolesCanLogin / consumerCanRegister；smoke:m1 注册 | docs/m0/login.png、docs/m1/register-success.png | AC-EC-001 |
| FR-EC-002 | UC-EC-001 | UI-EC-011 | M1FlowIntegrationTest.consumerCanCreateAddressAndUpdateProfile；个人中心 UI | docs/m1/home.png | AC-EC-001 |
| FR-EC-003 | UC-EC-001 | UI-EC-005、UI-EC-011 | M1FlowIntegrationTest.consumerCanCreateAddressAndUpdateProfile；smoke:m1 结算 | docs/m1/checkout.png | AC-EC-001 |
| FR-EC-004 | UC-EC-002 | UI-EC-001、UI-EC-002 | M1FlowIntegrationTest.fullPurchaseFlow；layout-check consumer-home | docs/m1/home.png、docs/m4/msedge-1366x768-consumer-home.png | AC-EC-002 |
| FR-EC-005 | UC-EC-002、UC-EC-009 | UI-EC-003 | M1FlowIntegrationTest.fullPurchaseFlow；M3ReviewGovernanceIntegrationTest.reviewReplyAndAdminHideFlow；layout-check consumer-product | docs/m3/product-reviews.png | AC-EC-002 |
| FR-EC-006 | UC-EC-003 | UI-EC-004、UI-EC-011 | M1FlowIntegrationTest.fullPurchaseFlow；收藏 UI | docs/m1/product.png | AC-EC-002 |
| FR-EC-007 | UC-EC-003 | UI-EC-004 | M1FlowIntegrationTest.fullPurchaseFlow / soldOutSkuCannotBeAddedToCart；smoke:m1 | docs/m1/cart.png | AC-EC-002 |
| FR-EC-008 | UC-EC-004 | UI-EC-005 | M1FlowIntegrationTest.fullPurchaseFlow / duplicateClientRequestIdReturnsSameOrder；M4IdempotencyIntegrationTest.duplicateCreateOrderReturnsSameOrderAndDoesNotDuplicate | docs/m1/checkout.png | AC-EC-003 |
| FR-EC-009 | UC-EC-005 | UI-EC-006 | M1FlowIntegrationTest.fullPurchaseFlow；M4IdempotencyIntegrationTest.duplicatePaymentDeductsStockOnlyOnce / failedPaymentDoesNotDeductAndRetryCanSucceed | docs/m1/pay-success.png | AC-EC-003 |
| FR-EC-010 | UC-EC-004—007 | UI-EC-007、UI-EC-008 | M1FlowIntegrationTest.fullPurchaseFlow；M4RbacIntegrationTest.consumerCannotReadOrOperateOtherConsumerData | docs/m1/order-completed.png | AC-EC-003 |
| FR-EC-011 | UC-EC-006 | UI-EC-007 | M1FlowIntegrationTest.cancelledOrderCannotBePaid | docs/m1/order-completed.png | AC-EC-003 |
| FR-EC-012 | UC-EC-007 | UI-EC-007 | M1FlowIntegrationTest.fullPurchaseFlow / expiredShippedOrderIsAutoConfirmed | docs/m1/order-completed.png | AC-EC-003 |
| FR-EC-013 | UC-EC-008 | UI-EC-008、UI-EC-009 | M2AfterSaleIntegrationTest onlyRefund/returnRefund/exchange；M4IdempotencyIntegrationTest.duplicateAfterSale... | docs/m2/apply-only-refund.png | AC-EC-004 |
| FR-EC-014 | UC-EC-008 | UI-EC-009 | M2AfterSaleIntegrationTest.returnRefundFlowRestoresStock；smoke:m2 return logistics | docs/m2/return-logistics.png | AC-EC-004 |
| FR-EC-015 | UC-EC-008 | UI-EC-009 | M2AfterSaleIntegrationTest 全部售后流转测试；smoke:m2 | docs/m2/after-sale-pending.png | AC-EC-004 |
| FR-EC-016 | UC-EC-009 | UI-EC-010 | M3ReviewGovernanceIntegrationTest.reviewReplyAndAdminHideFlow / reviewEachItemOnceAndAverageRating / reviewWindowAndRefundedOrderAreRejected / exchangeCompletionRestartsReviewWindow | docs/m3/review-submitted.png | AC-EC-005 |
| FR-EC-017 | UC-EC-009 | UI-EC-003、UI-EC-010 | M3ReviewGovernanceIntegrationTest.reviewReplyAndAdminHideFlow；smoke:m3 merchant reply/product reviews | docs/m3/product-reviews.png、docs/m3/merchant-replied.png | AC-EC-005 |
| FR-EC-018 | UC-EC-010 | UI-EC-010 | M3ReviewGovernanceIntegrationTest.reportCanHideOrRejectAndNotifyReporter；只消费者可举报测试 | docs/m3/report-submitted.png | AC-EC-005 |
| FR-EC-019 | UC-EC-001、UC-EC-010 | UI-EC-011 | M3MerchantAdminIntegrationTest.adminAccountCategoryMessagesAndOverviewFlow；smoke:m3 reporter message | docs/m3/consumer-messages.png | AC-EC-001 |
| FR-EC-020 | UC-EC-011 | UI-EC-020 | M3MerchantAdminIntegrationTest.merchantProductInventoryAndAdminForceOffFlow（店铺改名） | M3 测试证据 | AC-EC-006 |
| FR-EC-021 | UC-EC-011 | UI-EC-020、UI-EC-021 | M3MerchantAdminIntegrationTest.merchantProductInventoryAndAdminForceOffFlow；smoke:m3 新建商品 | docs/m3/merchant-product-edit.png、docs/m3/merchant-products.png | AC-EC-006 |
| FR-EC-022 | UC-EC-011 | UI-EC-021、UI-EC-022 | M3MerchantAdminIntegrationTest...（库存调整/日志）；smoke:m3 库存调整 | docs/m3/merchant-inventory.png | AC-EC-006 |
| FR-EC-023 | UC-EC-012 | UI-EC-023 | M1FlowIntegrationTest.fullPurchaseFlow；M4RbacIntegrationTest.merchantMatrixAndShopDataScope | docs/m1/merchant-orders.png | AC-EC-006 |
| FR-EC-024 | UC-EC-012 | UI-EC-023 | M1FlowIntegrationTest.fullPurchaseFlow；smoke:m1 商家发货 | docs/m1/merchant-orders.png | AC-EC-006 |
| FR-EC-025 | UC-EC-013 | UI-EC-024 | M2AfterSaleIntegrationTest.onlyRefund... / rejectAndCancelReturnOrderToPreviousStatus / autoApproveExpiredOnlyRefund | docs/m2/merchant-after-sales.png | AC-EC-006 |
| FR-EC-026 | UC-EC-013 | UI-EC-024 | M2AfterSaleIntegrationTest.returnRefundFlowRestoresStock / autoConfirmExpiredReceiptMovesToRefunding | docs/m2/merchant-after-sales.png | AC-EC-006 |
| FR-EC-027 | UC-EC-013 | UI-EC-024 | M2AfterSaleIntegrationTest.exchangeFlowDeductsReplacementStock / exchangeReshipReminderSetsFlag；smoke:m2 | docs/m2/reship-dialog.png、docs/m2/exchange-completed.png | AC-EC-006 |
| FR-EC-028 | UC-EC-013 | UI-EC-024 | M4RbacIntegrationTest.merchantMatrixAndShopDataScope；M2 列表测试 | docs/m2/merchant-after-sales.png | AC-EC-006 |
| FR-EC-029 | UC-EC-014 | UI-EC-025 | M3ReviewGovernanceIntegrationTest.reviewReplyAndAdminHideFlow；smoke:m3 | docs/m3/merchant-replied.png | AC-EC-006 |
| FR-EC-030 | UC-EC-014 | UI-EC-025 | M3ReviewGovernanceIntegrationTest.reviewReply...；smoke:m3 merchant reviews | docs/m3/merchant-reviews.png | AC-EC-006 |
| FR-EC-031 | UC-EC-014 | UI-EC-025 | M3MerchantAdminIntegrationTest.adminAccountCategoryMessagesAndOverviewFlow；商家概览 UI | docs/m3/merchant-reviews.png | AC-EC-006 |
| FR-EC-032 | UC-EC-014 | UI-EC-025 | M3MerchantAdminIntegrationTest...；smoke:m3 merchant messages | docs/m3/merchant-messages.png | AC-EC-006 |
| FR-EC-033 | UC-EC-015 | UI-EC-030 | M3MerchantAdminIntegrationTest.adminAccountCategoryMessagesAndOverviewFlow；smoke:m3 禁用/恢复 | docs/m3/admin-accounts.png | AC-EC-007 |
| FR-EC-034 | UC-EC-015 | UI-EC-030 | M3MerchantAdminIntegrationTest.adminAccountCategoryMessagesAndOverviewFlow（创建商家并登录） | M3 测试证据 | AC-EC-007 |
| FR-EC-035 | UC-EC-015 | UI-EC-031 | M3MerchantAdminIntegrationTest...；smoke:m3 新增分类 | docs/m3/admin-catalog.png | AC-EC-007 |
| FR-EC-036 | UC-EC-016 | UI-EC-031 | M3MerchantAdminIntegrationTest.merchantProductInventoryAndAdminForceOffFlow | M3 测试证据 | AC-EC-007 |
| FR-EC-037 | UC-EC-017 | UI-EC-032 | M4RbacIntegrationTest.adminMatrixAndForbiddenTradeMutations；smoke:m3 admin orders | docs/m3/admin-orders.png | AC-EC-007 |
| FR-EC-038 | UC-EC-018 | UI-EC-033 | M3ReviewGovernanceIntegrationTest.reviewReplyAndAdminHideFlow；smoke:m3 hide | docs/m3/admin-reports.png、docs/m3/admin-report-handled.png | AC-EC-007 |
| FR-EC-039 | UC-EC-018 | UI-EC-033 | M3ReviewGovernanceIntegrationTest.reportCanHideOrRejectAndNotifyReporter；smoke:m3 | docs/m3/admin-report-handled.png | AC-EC-007 |
| FR-EC-040 | UC-EC-019 | UI-EC-034 | M3MerchantAdminIntegrationTest...；smoke:m3 admin dashboard/insights | docs/m3/admin-dashboard.png、docs/m3/admin-insights.png | AC-EC-007 |
| FR-EC-041 | UC-EC-019 | UI-EC-034 | M3MerchantAdminIntegrationTest...；smoke:m3 admin insights | docs/m3/admin-insights.png | AC-EC-007 |

## 证据说明

- 后端集成测试：`backend/src/test/java/com/ec/platform/{auth,order,m3,m4,state}`，共 47 个测试全过。
- UI 冒烟：`npm run smoke:m1`、`smoke:m2`、`smoke:m3`；并发：`npm run concurrency`；布局：`npm run layout:check`。
- 截图目录：`docs/m0/`、`docs/m1/`、`docs/m2/`、`docs/m3/`、`docs/m4/`。
- FR-EC-031、FR-EC-041 为 Should，已实现并纳入验收；不改变 Must 基线。
- 管理端“全量只读/治理”边界见 `M4RbacIntegrationTest.adminMatrixAndForbiddenTradeMutations`；管理员改交易/评价原文的接口不存在。
