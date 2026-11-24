-- P1.1 采购单商家自定义：系统仍给建议量，商家保存的版本用于打印/导出
USE ec_platform;

CREATE TABLE IF NOT EXISTS `prep_purchase_lists` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint NOT NULL,
  `prep_date` date NOT NULL,
  `note` varchar(200) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prep_purchase_lists_shop_date` (`shop_id`,`prep_date`),
  CONSTRAINT `fk_prep_purchase_lists_shop` FOREIGN KEY (`shop_id`) REFERENCES `shops` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `prep_purchase_lines` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `list_id` bigint NOT NULL,
  `name` varchar(50) NOT NULL,
  `unit` varchar(10) NOT NULL,
  `quantity` decimal(10,3) NOT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prep_purchase_lines_list_name_unit` (`list_id`,`name`,`unit`),
  KEY `idx_prep_purchase_lines_list` (`list_id`),
  CONSTRAINT `fk_prep_purchase_lines_list` FOREIGN KEY (`list_id`) REFERENCES `prep_purchase_lists` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
