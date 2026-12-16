-- EC Platform MySQL schema (M4)
-- EC Platform 数据库结构；数据库名默认 ec_platform。
CREATE DATABASE IF NOT EXISTS ec_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE ec_platform;


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `addresses`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `addresses` (
  `is_default` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `phone` varchar(20) NOT NULL,
  `receiver` varchar(30) NOT NULL,
  `address_line` varchar(300) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_addresses_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `after_sales`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `after_sales` (
  `exchange_quantity` int DEFAULT NULL,
  `reship_reminded` bit(1) NOT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `exchange_sku_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `receipt_deadline` datetime(6) DEFAULT NULL,
  `received_at` datetime(6) DEFAULT NULL,
  `refund_amount_cents` bigint NOT NULL,
  `reship_remind_at` datetime(6) DEFAULT NULL,
  `return_deadline` datetime(6) DEFAULT NULL,
  `return_shipped_at` datetime(6) DEFAULT NULL,
  `review_deadline` datetime(6) DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `shop_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `user_id` bigint NOT NULL,
  `after_sale_no` varchar(40) NOT NULL,
  `order_no` varchar(40) NOT NULL,
  `reship_logistics_company` varchar(50) DEFAULT NULL,
  `reship_logistics_no` varchar(50) DEFAULT NULL,
  `return_logistics_company` varchar(50) DEFAULT NULL,
  `return_logistics_no` varchar(50) DEFAULT NULL,
  `exchange_sku_name` varchar(100) DEFAULT NULL,
  `return_address` varchar(300) DEFAULT NULL,
  `reason` varchar(500) NOT NULL,
  `reject_reason` varchar(500) DEFAULT NULL,
  `pre_order_status` enum('AFTER_SALE','CANCELLED','COMPLETED','PENDING_PAYMENT','PENDING_RECEIPT','PENDING_SHIPMENT','REFUNDED') NOT NULL,
  `status` enum('CLOSED','COMPLETED','PENDING_BUYER_RETURN','PENDING_MERCHANT_RECEIPT','PENDING_MERCHANT_REVIEW','PENDING_RESHIP','REFUNDING','REJECTED') NOT NULL,
  `type` enum('EXCHANGE','ONLY_REFUND','RETURN_REFUND') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_after_sales_no` (`after_sale_no`),
  UNIQUE KEY `uk_after_sales_order` (`order_id`),
  KEY `idx_after_sales_shop_created` (`shop_id`,`created_at`),
  KEY `idx_after_sales_user_created` (`user_id`,`created_at`),
  KEY `idx_after_sales_status_review` (`status`,`review_deadline`),
  KEY `idx_after_sales_status_return` (`status`,`return_deadline`),
  KEY `idx_after_sales_status_receipt` (`status`,`receipt_deadline`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `cart_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cart_items` (
  `quantity` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `sku_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cart_user_sku` (`user_id`,`sku_id`),
  KEY `FKaupmmpkdyywh0qpwp3rjwdf2d` (`sku_id`),
  CONSTRAINT `FKaupmmpkdyywh0qpwp3rjwdf2d` FOREIGN KEY (`sku_id`) REFERENCES `skus` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `categories`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `categories` (
  `active` bit(1) NOT NULL,
  `sort_order` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `favorites`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `favorites` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `spu_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorites_user_spu` (`user_id`,`spu_id`),
  KEY `FK1ke12rkgrv2676cvrkfaq1ylc` (`spu_id`),
  CONSTRAINT `FK1ke12rkgrv2676cvrkfaq1ylc` FOREIGN KEY (`spu_id`) REFERENCES `spus` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `health_profiles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `health_profiles` (
  `height_cm` int NOT NULL,
  `weight_kg` double NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `allergens` varchar(200) DEFAULT NULL,
  `diet_tags` varchar(200) DEFAULT NULL,
  `goal` enum('BALANCED','FAT_LOSS','MUSCLE_GAIN','SUGAR_CONTROL') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_health_profiles_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `messages`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `messages` (
  `is_read` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `title` varchar(100) NOT NULL,
  `link` varchar(200) DEFAULT NULL,
  `content` varchar(500) NOT NULL,
  `type` enum('AFTER_SALE','ORDER','REPORT','REVIEW','SYSTEM') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_messages_user_created` (`user_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `operation_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `operation_logs` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `operator_id` bigint NOT NULL,
  `target_type` varchar(30) NOT NULL,
  `action` varchar(50) NOT NULL,
  `action_label` varchar(50) NOT NULL,
  `operator_name` varchar(50) DEFAULT NULL,
  `target_id` varchar(60) DEFAULT NULL,
  `target_name` varchar(120) DEFAULT NULL,
  `reason` varchar(300) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_operation_logs_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `order_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_items` (
  `quantity` int NOT NULL,
  `reviewed` bit(1) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `price_cents` bigint NOT NULL,
  `sku_id` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `subtotal_cents` bigint NOT NULL,
  `sku_name` varchar(50) NOT NULL,
  `spu_title` varchar(100) NOT NULL,
  `main_image` varchar(300) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKbioxgbv59vetrxe0ejfubep1w` (`order_id`),
  KEY `idx_order_items_spu` (`spu_id`),
  CONSTRAINT `FKbioxgbv59vetrxe0ejfubep1w` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `orders`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders` (
  `auto_confirm_deadline` datetime(6) DEFAULT NULL,
  `cancel_deadline` datetime(6) DEFAULT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `paid_at` datetime(6) DEFAULT NULL,
  `shipped_at` datetime(6) DEFAULT NULL,
  `shop_id` bigint NOT NULL,
  `total_cents` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `phone` varchar(20) NOT NULL,
  `receiver` varchar(30) NOT NULL,
  `order_no` varchar(40) NOT NULL,
  `logistics_company` varchar(50) DEFAULT NULL,
  `logistics_no` varchar(50) DEFAULT NULL,
  `client_request_id` varchar(64) DEFAULT NULL,
  `address_line` varchar(300) NOT NULL,
  `fulfillment_type` varchar(20) NOT NULL DEFAULT 'DELIVERY',
  `pickup_slot` varchar(30) DEFAULT NULL,
  `pickup_date` date DEFAULT NULL,
  `pickup_code` varchar(6) DEFAULT NULL,
  `picked_up_at` datetime(6) DEFAULT NULL,
  `picked_up_by` bigint DEFAULT NULL,
  `picked_up_by_name` varchar(50) DEFAULT NULL,
  `status` enum('AFTER_SALE','CANCELLED','COMPLETED','PENDING_PAYMENT','PENDING_RECEIPT','PENDING_SHIPMENT','REFUNDED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_orders_order_no` (`order_no`),
  UNIQUE KEY `uk_orders_user_request` (`user_id`,`client_request_id`),
  UNIQUE KEY `uk_orders_pickup_code` (`shop_id`,`pickup_date`,`pickup_code`),
  KEY `idx_orders_shop_created` (`shop_id`,`created_at`),
  KEY `idx_orders_user_created` (`user_id`,`created_at`),
  KEY `idx_orders_status_cancel` (`status`,`cancel_deadline`),
  KEY `idx_orders_status_auto_confirm` (`status`,`auto_confirm_deadline`),
  KEY `idx_orders_pickup` (`shop_id`,`pickup_date`,`fulfillment_type`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `amount_cents` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `paid_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `order_no` varchar(40) NOT NULL,
  `status` enum('FAILED','SUCCESS') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payments_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `review_replies`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `review_replies` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `review_id` bigint NOT NULL,
  `shop_id` bigint NOT NULL,
  `content` varchar(500) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_review_replies_review` (`review_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `review_reports`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `review_reports` (
  `created_at` datetime(6) NOT NULL,
  `handled_at` datetime(6) DEFAULT NULL,
  `handled_by` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `reporter_id` bigint NOT NULL,
  `review_id` bigint NOT NULL,
  `handled_by_name` varchar(50) DEFAULT NULL,
  `reporter_nickname` varchar(50) DEFAULT NULL,
  `handle_reason` varchar(300) DEFAULT NULL,
  `reason` varchar(300) NOT NULL,
  `status` enum('HIDDEN','PENDING','REJECTED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_review_reports_review_reporter` (`review_id`,`reporter_id`),
  KEY `idx_review_reports_status` (`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `reviews`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reviews` (
  `hidden` bit(1) NOT NULL,
  `rating` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `hidden_at` datetime(6) DEFAULT NULL,
  `hidden_by` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `order_item_id` bigint NOT NULL,
  `shop_id` bigint NOT NULL,
  `sku_id` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `order_no` varchar(40) NOT NULL,
  `sku_name` varchar(50) NOT NULL,
  `user_nickname` varchar(50) DEFAULT NULL,
  `spu_title` varchar(100) NOT NULL,
  `hidden_reason` varchar(300) DEFAULT NULL,
  `main_image` varchar(300) DEFAULT NULL,
  `images` varchar(600) DEFAULT NULL,
  `content` varchar(500) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reviews_order_item` (`order_item_id`),
  KEY `idx_reviews_spu` (`spu_id`,`hidden`,`created_at`),
  KEY `idx_reviews_shop` (`shop_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `shops`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shops` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(80) NOT NULL,
  `contact` varchar(100) DEFAULT NULL,
  `intro` varchar(300) DEFAULT NULL,
  `return_address` varchar(300) DEFAULT NULL,
  `status` enum('ACTIVE','DISABLED') NOT NULL DEFAULT 'ACTIVE',
  `status_reason` varchar(200) DEFAULT NULL,
  `status_changed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_shops_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `skus`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `skus` (
  `active` bit(1) NOT NULL,
  `stock` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `price_cents` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK6vdy4ys119wnr6v47e3oipr2g` (`spu_id`),
  CONSTRAINT `FK6vdy4ys119wnr6v47e3oipr2g` FOREIGN KEY (`spu_id`) REFERENCES `spus` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `spus`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `spus` (
  `category_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `force_off_at` datetime(6) DEFAULT NULL,
  `forced_off_by` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint NOT NULL,
  `title` varchar(100) NOT NULL,
  `subtitle` varchar(200) DEFAULT NULL,
  `force_off_reason` varchar(300) DEFAULT NULL,
  `main_image` varchar(300) DEFAULT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `calories` int NOT NULL DEFAULT 0,
  `protein_grams` int NOT NULL DEFAULT 0,
  `carbs_grams` int NOT NULL DEFAULT 0,
  `fat_grams` int NOT NULL DEFAULT 0,
  `allergens` varchar(200) DEFAULT NULL,
  `diet_tags` varchar(200) DEFAULT NULL,
  `goal_tags` varchar(200) DEFAULT NULL,
  `pre_force_status` enum('FORCED_OFF','OFF_SALE','ON_SALE') DEFAULT NULL,
  `status` enum('FORCED_OFF','OFF_SALE','ON_SALE') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK4kgs60kg9mleh4cp17vqmhkp0` (`category_id`),
  KEY `FKl7akjddfl5olc08k1i9p42ym3` (`shop_id`),
  KEY `idx_spus_shop_status` (`shop_id`,`status`),
  CONSTRAINT `FK4kgs60kg9mleh4cp17vqmhkp0` FOREIGN KEY (`category_id`) REFERENCES `categories` (`id`),
  CONSTRAINT `FKl7akjddfl5olc08k1i9p42ym3` FOREIGN KEY (`shop_id`) REFERENCES `shops` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `spu_ingredients`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `spu_ingredients` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `prep_purchase_lines`;
DROP TABLE IF EXISTS `prep_purchase_lists`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prep_purchase_lists` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prep_purchase_lines` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `prep_snapshot_items`;
DROP TABLE IF EXISTS `prep_snapshot_lines`;
DROP TABLE IF EXISTS `prep_snapshots`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prep_snapshots` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prep_snapshot_items` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `prep_snapshot_lines` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `subscription_pickups`;
DROP TABLE IF EXISTS `shop_pickup_slots`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shop_pickup_slots` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `subscription_pickups` (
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
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `stock_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_logs` (
  `after_stock` int NOT NULL,
  `before_stock` int NOT NULL,
  `delta` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `operator_user_id` bigint DEFAULT NULL,
  `shop_id` bigint NOT NULL,
  `sku_id` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `operator_name` varchar(50) DEFAULT NULL,
  `sku_name` varchar(50) NOT NULL,
  `spu_title` varchar(100) NOT NULL,
  `reason` varchar(200) NOT NULL,
  `source` enum('AFTER_SALE_RESTORE','EXCHANGE_RESHIP','MANUAL','ORDER_PAY','PRODUCT_CREATE','PRODUCT_EDIT') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_stock_logs_shop_created` (`shop_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `meal_subscriptions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `meal_subscriptions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `shop_id` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `spu_title` varchar(100) NOT NULL,
  `pickup_slot` varchar(30) NOT NULL,
  `weekdays` varchar(50) NOT NULL,
  `start_date` date NOT NULL,
  `quantity` int NOT NULL,
  `unit_price_cents` bigint NOT NULL DEFAULT '0',
  `weekly_price_cents` bigint NOT NULL DEFAULT '0',
  `paid_at` datetime(6) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_meal_subscriptions_user` (`user_id`),
  KEY `idx_meal_subscriptions_shop_status` (`shop_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `daily_menu_items`;
DROP TABLE IF EXISTS `daily_menus`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `daily_menus` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint NOT NULL,
  `menu_date` date NOT NULL,
  `cutoff_at` datetime(6) NOT NULL,
  `pickup_note` varchar(200) DEFAULT NULL,
  `published` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_daily_menus_shop_date` (`shop_id`,`menu_date`),
  KEY `idx_daily_menus_shop` (`shop_id`),
  CONSTRAINT `fk_daily_menus_shop` FOREIGN KEY (`shop_id`) REFERENCES `shops` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `daily_menu_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `daily_menu_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `menu_id` bigint NOT NULL,
  `spu_id` bigint NOT NULL,
  `quota` int NOT NULL,
  `sold_count` int NOT NULL,
  `sort_order` int NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_daily_menu_item_spu` (`menu_id`,`spu_id`),
  KEY `idx_daily_menu_items_menu` (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `login_audits`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `login_audits` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `user_id` bigint DEFAULT NULL,
  `success` bit(1) NOT NULL,
  `ip` varchar(45) DEFAULT NULL,
  `user_agent` varchar(300) DEFAULT NULL,
  `failure_reason` varchar(120) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_login_audits_created` (`created_at`),
  KEY `idx_login_audits_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint DEFAULT NULL,
  `status_changed_at` datetime(6) DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `nickname` varchar(50) DEFAULT NULL,
  `username` varchar(50) NOT NULL,
  `password_hash` varchar(100) NOT NULL,
  `status_reason` varchar(200) DEFAULT NULL,
  `role` enum('ADMIN','CONSUMER','MERCHANT') NOT NULL,
  `status` enum('ACTIVE','DISABLED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`),
  KEY `idx_users_shop` (`shop_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

