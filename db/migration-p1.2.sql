-- P1.2 截单锁定：固化备餐单 + 商家采购单，之后变动只做差值提示
USE ec_platform;

CREATE TABLE IF NOT EXISTS `prep_snapshots` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint NOT NULL,
  `prep_date` date NOT NULL,
  `cutoff_at` datetime(6) DEFAULT NULL,
  `subscription_portions` int NOT NULL,
  `sold_count` int NOT NULL,
  `total_portions` int NOT NULL,
  `purchase_note` varchar(200) DEFAULT NULL,
  `locked_at` datetime(6) NOT NULL,
  `locked_by` bigint NOT NULL,
  `locked_by_name` varchar(50) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prep_snapshots_shop_date` (`shop_id`,`prep_date`),
  CONSTRAINT `fk_prep_snapshots_shop` FOREIGN KEY (`shop_id`) REFERENCES `shops` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `prep_snapshot_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `snapshot_id` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `title` varchar(100) NOT NULL,
  `main_image` varchar(300) DEFAULT NULL,
  `on_menu` bit(1) NOT NULL,
  `sold_count` int NOT NULL,
  `subscription_portions` int NOT NULL,
  `total_portions` int NOT NULL,
  `slots_text` varchar(300) DEFAULT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prep_snapshot_items_snapshot_spu` (`snapshot_id`,`spu_id`),
  KEY `idx_prep_snapshot_items_snapshot` (`snapshot_id`),
  CONSTRAINT `fk_prep_snapshot_items_snapshot` FOREIGN KEY (`snapshot_id`) REFERENCES `prep_snapshots` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `prep_snapshot_lines` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `snapshot_id` bigint NOT NULL,
  `name` varchar(50) NOT NULL,
  `unit` varchar(10) NOT NULL,
  `quantity` decimal(10,3) NOT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prep_snapshot_lines_snapshot_name_unit` (`snapshot_id`,`name`,`unit`),
  KEY `idx_prep_snapshot_lines_snapshot` (`snapshot_id`),
  CONSTRAINT `fk_prep_snapshot_lines_snapshot` FOREIGN KEY (`snapshot_id`) REFERENCES `prep_snapshots` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
