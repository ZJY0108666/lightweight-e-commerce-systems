-- P5 阶段优化：午餐订阅补充单价、周预估费用与模拟支付时间
USE ec_platform;

ALTER TABLE `meal_subscriptions`
  ADD COLUMN `unit_price_cents` bigint NOT NULL DEFAULT 0 AFTER `quantity`,
  ADD COLUMN `weekly_price_cents` bigint NOT NULL DEFAULT 0 AFTER `unit_price_cents`,
  ADD COLUMN `paid_at` datetime(6) DEFAULT NULL AFTER `weekly_price_cents`;
