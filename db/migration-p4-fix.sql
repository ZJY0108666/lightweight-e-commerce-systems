-- P4 阶段修复：补齐高频查询与定时任务索引
USE ec_platform;

ALTER TABLE `orders`
  ADD INDEX `idx_orders_user_created` (`user_id`, `created_at`),
  ADD INDEX `idx_orders_status_cancel` (`status`, `cancel_deadline`),
  ADD INDEX `idx_orders_status_auto_confirm` (`status`, `auto_confirm_deadline`);

ALTER TABLE `after_sales`
  ADD INDEX `idx_after_sales_user_created` (`user_id`, `created_at`),
  ADD INDEX `idx_after_sales_status_review` (`status`, `review_deadline`),
  ADD INDEX `idx_after_sales_status_return` (`status`, `return_deadline`),
  ADD INDEX `idx_after_sales_status_receipt` (`status`, `receipt_deadline`);

ALTER TABLE `addresses`
  ADD INDEX `idx_addresses_user` (`user_id`);

ALTER TABLE `order_items`
  ADD INDEX `idx_order_items_spu` (`spu_id`);

ALTER TABLE `users`
  ADD INDEX `idx_users_shop` (`shop_id`);
