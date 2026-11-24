-- P1 备餐中心：商品每份配方（采购单 = 每份用量 × 当天合计份数）
USE ec_platform;

CREATE TABLE IF NOT EXISTS `spu_ingredients` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `spu_id` bigint NOT NULL,
  `name` varchar(50) NOT NULL,
  `quantity_per_portion` decimal(10,3) NOT NULL,
  `unit` varchar(10) NOT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_spu_ingredients_spu_name_unit` (`spu_id`,`name`,`unit`),
  KEY `idx_spu_ingredients_spu` (`spu_id`),
  CONSTRAINT `fk_spu_ingredients_spu` FOREIGN KEY (`spu_id`) REFERENCES `spus` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
