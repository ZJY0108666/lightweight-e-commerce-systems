-- P3 取餐：自提时段容量 + 订阅取餐码/核销
USE ec_platform;

CREATE TABLE IF NOT EXISTS `shop_pickup_slots` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint NOT NULL,
  `slot` varchar(30) NOT NULL,
  `capacity` int NOT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_shop_pickup_slots_shop_slot` (`shop_id`,`slot`),
  CONSTRAINT `fk_shop_pickup_slots_shop` FOREIGN KEY (`shop_id`) REFERENCES `shops` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `subscription_pickups` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `subscription_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `shop_id` bigint NOT NULL,
  `pickup_date` date NOT NULL,
  `pickup_slot` varchar(30) NOT NULL,
  `spu_id` bigint NOT NULL,
  `spu_title` varchar(100) NOT NULL,
  `quantity` int NOT NULL,
  `code` varchar(6) NOT NULL,
  `status` varchar(20) NOT NULL,
  `picked_up_at` datetime(6) DEFAULT NULL,
  `picked_up_by` bigint DEFAULT NULL,
  `picked_up_by_name` varchar(50) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subscription_pickups_sub_date` (`subscription_id`,`pickup_date`),
  UNIQUE KEY `uk_subscription_pickups_shop_date_code` (`shop_id`,`pickup_date`,`code`),
  KEY `idx_subscription_pickups_shop_date` (`shop_id`,`pickup_date`,`status`),
  KEY `idx_subscription_pickups_user_date` (`user_id`,`pickup_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
