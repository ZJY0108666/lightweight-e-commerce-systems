-- P3.1 单次每日菜单订单自提：订单履约类型 + 自提时段/取餐码/核销
USE ec_platform;

ALTER TABLE `orders`
  ADD COLUMN `fulfillment_type` varchar(20) NOT NULL DEFAULT 'DELIVERY' AFTER `address_line`,
  ADD COLUMN `pickup_slot` varchar(30) DEFAULT NULL AFTER `fulfillment_type`,
  ADD COLUMN `pickup_date` date DEFAULT NULL AFTER `pickup_slot`,
  ADD COLUMN `pickup_code` varchar(6) DEFAULT NULL AFTER `pickup_date`,
  ADD COLUMN `picked_up_at` datetime(6) DEFAULT NULL AFTER `pickup_code`,
  ADD COLUMN `picked_up_by` bigint DEFAULT NULL AFTER `picked_up_at`,
  ADD COLUMN `picked_up_by_name` varchar(50) DEFAULT NULL AFTER `picked_up_by`,
  ADD UNIQUE KEY `uk_orders_pickup_code` (`shop_id`,`pickup_date`,`pickup_code`),
  ADD KEY `idx_orders_pickup` (`shop_id`,`pickup_date`,`fulfillment_type`,`status`);
