-- EC Platform MySQL seed data (M4 demo)
-- 演示种子数据：2 个店铺、5 个分类、12 个商品、16 个 SKU、4 个账号、1 个默认地址；两店各有一份今日菜单。
USE ec_platform;
SET FOREIGN_KEY_CHECKS=0;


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

/*!40000 ALTER TABLE `shops` DISABLE KEYS */;
INSERT INTO `shops` (`id`, `name`, `contact`, `intro`, `return_address`, `status`) VALUES (1,'轻食小铺','营业时间 10:00–20:00','新鲜、轻负担的日常餐食，适合工作日午间与下午茶。','上海市徐汇区漕溪北路 88 号 6 楼 601（轻食小铺退货处）','ACTIVE');
INSERT INTO `shops` (`id`, `name`, `contact`, `intro`, `return_address`, `status`) VALUES (2,'暖谷食堂','营业时间 10:30–20:30','暖胃家常饭，适合想吃一顿热乎的午间。','上海市徐汇区漕溪北路 90 号 1 楼（暖谷食堂退货处）','ACTIVE');
/*!40000 ALTER TABLE `shops` ENABLE KEYS */;

/*!40000 ALTER TABLE `categories` DISABLE KEYS */;
INSERT INTO `categories` (`active`, `sort_order`, `id`, `name`) VALUES (_binary '',1,1,'轻食沙拉');
INSERT INTO `categories` (`active`, `sort_order`, `id`, `name`) VALUES (_binary '',2,2,'谷物碗');
INSERT INTO `categories` (`active`, `sort_order`, `id`, `name`) VALUES (_binary '',3,3,'汤品');
INSERT INTO `categories` (`active`, `sort_order`, `id`, `name`) VALUES (_binary '',4,4,'热食');
INSERT INTO `categories` (`active`, `sort_order`, `id`, `name`) VALUES (_binary '',5,5,'饮品');
/*!40000 ALTER TABLE `categories` ENABLE KEYS */;

/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` (`created_at`, `id`, `shop_id`, `status_changed_at`, `phone`, `nickname`, `username`, `password_hash`, `status_reason`, `role`, `status`) VALUES ('2026-10-29 18:06:14.188548',1,NULL,NULL,'13800001234','小达','consumer','$2a$10$uTV6XDxh4gABpGXqnalMTeSZE6zRINIR07aUX75zQJep0SnNj2NR2',NULL,'CONSUMER','ACTIVE');
INSERT INTO `users` (`created_at`, `id`, `shop_id`, `status_changed_at`, `phone`, `nickname`, `username`, `password_hash`, `status_reason`, `role`, `status`) VALUES ('2026-10-29 18:06:14.282892',2,1,NULL,NULL,'轻食小铺','merchant','$2a$10$i8gfeZBYurhVboK.qfZHoO3Gc/aiYU6TJFnp9DP.YCuse1Ehrreu2',NULL,'MERCHANT','ACTIVE');
INSERT INTO `users` (`created_at`, `id`, `shop_id`, `status_changed_at`, `phone`, `nickname`, `username`, `password_hash`, `status_reason`, `role`, `status`) VALUES ('2026-10-29 18:06:14.357371',3,NULL,NULL,NULL,'平台管理员','admin','$2a$10$4A4KEtqHuXZBj2l36qnWK.s8dGQdPgjeWZ89LzMnirq8qejC.b5Qy',NULL,'ADMIN','ACTIVE');
INSERT INTO `users` (`created_at`, `id`, `shop_id`, `status_changed_at`, `phone`, `nickname`, `username`, `password_hash`, `status_reason`, `role`, `status`) VALUES (NOW(6),4,2,NULL,NULL,'暖谷食堂','merchant2','$2a$10$i8gfeZBYurhVboK.qfZHoO3Gc/aiYU6TJFnp9DP.YCuse1Ehrreu2',NULL,'MERCHANT','ACTIVE');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;

/*!40000 ALTER TABLE `spus` DISABLE KEYS */;
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (2,'2026-10-29 18:06:14.436705',NULL,NULL,1,1,'香煎鸡胸藜麦碗','高蛋白 · 低负担 · 现做',NULL,'/products/quinoa-bowl.svg','香煎鸡胸配藜麦、时蔬与溏心蛋，酱汁分装，适合工作日午餐。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (1,'2026-10-29 18:06:14.451419',NULL,NULL,2,1,'牛油果鲜虾沙拉','清爽 · 弹嫩 · 油醋汁',NULL,'/products/shrimp-salad.svg','牛油果、鲜虾、混合生菜与小番茄，搭配柠檬油醋汁。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (3,'2026-10-29 18:06:14.455947',NULL,NULL,3,1,'南瓜浓汤配全麦面包','温热 · 绵密 · 低糖',NULL,'/products/pumpkin-soup.svg','烤南瓜打成的浓汤，搭配一片全麦面包，秋冬午间很合适。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (5,'2026-10-29 18:06:14.458946',NULL,NULL,4,1,'冷萃茉莉茶','无糖 · 清香 · 冰饮',NULL,'/products/jasmine-tea.svg','冷萃茉莉花茶，无糖无奶，适合搭配重口味主食。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (2,'2026-10-29 18:06:14.463453',NULL,NULL,5,1,'照烧鸡腿糙米饭','酱香 · 饱腹 · 现煎',NULL,'/products/teriyaki-bowl.svg','去骨鸡腿排照烧，配糙米、玉米与西兰花，酱汁单独分装。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (1,'2026-10-29 18:06:14.467456',NULL,NULL,6,1,'希腊酸奶莓果杯','酸甜 · 高蛋白 · 下午茶',NULL,'/products/yogurt.svg','希腊酸奶搭配蓝莓、草莓与少量坚果碎，适合下午加餐。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (4,'2026-10-29 18:06:14.471456',NULL,NULL,7,1,'罗勒番茄意面','素食 · 番茄 · 罗勒',NULL,'/products/pasta.svg','慢熬番茄酱汁配罗勒叶，可选标准份，现煮出餐。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (4,'2026-10-29 18:06:14.473964',NULL,NULL,8,1,'黑椒牛肉卷','现卷 · 黑椒 · 可双份',NULL,'/products/beef-wrap.svg','黑椒牛肉、洋葱与生菜卷入全麦饼皮，适合外带。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (2,NOW(6),NULL,NULL,9,2,'暖谷菌菇鸡腿饭','热乎 · 菌菇 · 现煎',NULL,'/products/teriyaki-bowl.svg','香煎鸡腿排配菌菇、糙米与时蔬，酱汁分装。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (3,NOW(6),NULL,NULL,10,2,'番茄牛腩汤','慢炖 · 酸甜 · 暖胃',NULL,'/products/pumpkin-soup.svg','番茄与牛腩慢炖，配一小份米饭，适合午间。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (5,NOW(6),NULL,NULL,11,2,'桂花乌龙茶','清香 · 无糖 · 冰饮',NULL,'/products/jasmine-tea.svg','桂花窨制乌龙茶，无糖无奶。',NULL,'ON_SALE');
INSERT INTO `spus` (`category_id`, `created_at`, `force_off_at`, `forced_off_by`, `id`, `shop_id`, `title`, `subtitle`, `force_off_reason`, `main_image`, `description`, `pre_force_status`, `status`) VALUES (4,NOW(6),NULL,NULL,12,2,'照烧豆腐饭','素食 · 酱香 · 饱腹',NULL,'/products/pasta.svg','照烧豆腐配糙米与西兰花，酱汁单独分装。',NULL,'ON_SALE');
/*!40000 ALTER TABLE `spus` ENABLE KEYS */;

/*!40000 ALTER TABLE `skus` DISABLE KEYS */;
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',30,1,3200,1,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',12,2,3900,1,'加量份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',25,3,2900,2,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',0,4,3500,2,'大份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',20,5,2200,3,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',50,6,1200,4,'中杯');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',40,7,1500,4,'大杯');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',18,8,3000,5,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',15,9,1800,6,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',16,10,2800,7,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',22,11,2600,8,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',10,12,4200,8,'双份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',20,13,3000,9,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',18,14,2600,10,'标准份');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',40,15,1300,11,'中杯');
INSERT INTO `skus` (`active`, `stock`, `id`, `price_cents`, `spu_id`, `name`) VALUES (_binary '',16,16,2400,12,'标准份');
/*!40000 ALTER TABLE `skus` ENABLE KEYS */;

/*!40000 ALTER TABLE `addresses` DISABLE KEYS */;
INSERT INTO `addresses` (`is_default`, `created_at`, `id`, `user_id`, `phone`, `receiver`, `address_line`) VALUES (_binary '','2026-10-29 18:06:14.495164',1,1,'13800001234','小达','上海市徐汇区漕溪北路 88 号 6 楼 601');
/*!40000 ALTER TABLE `addresses` ENABLE KEYS */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


SET FOREIGN_KEY_CHECKS=1;

SET NAMES utf8mb4;

-- M6 营养与目标标签（今日菜单/健康筛选）
UPDATE `spus` SET `calories`=480,`protein_grams`=35,`carbs_grams`=45,`fat_grams`=16,`allergens`='蛋',`diet_tags`='HIGH_PROTEIN,LOW_CALORIE',`goal_tags`='FAT_LOSS,MUSCLE_GAIN,BALANCED' WHERE `id`=1;
UPDATE `spus` SET `calories`=360,`protein_grams`=24,`carbs_grams`=22,`fat_grams`=22,`allergens`='甲壳类',`diet_tags`='HIGH_PROTEIN,GLUTEN_FREE,DAIRY_FREE',`goal_tags`='FAT_LOSS,BALANCED' WHERE `id`=2;
UPDATE `spus` SET `calories`=320,`protein_grams`=9,`carbs_grams`=48,`fat_grams`=11,`allergens`='麸质,乳制品',`diet_tags`='VEGETARIAN',`goal_tags`='BALANCED' WHERE `id`=3;
UPDATE `spus` SET `calories`=5,`protein_grams`=0,`carbs_grams`=1,`fat_grams`=0,`allergens`=NULL,`diet_tags`='VEGETARIAN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE',`goal_tags`='BALANCED' WHERE `id`=4;
UPDATE `spus` SET `calories`=560,`protein_grams`=32,`carbs_grams`=62,`fat_grams`=18,`allergens`='大豆,麸质',`diet_tags`='HIGH_PROTEIN',`goal_tags`='MUSCLE_GAIN,BALANCED' WHERE `id`=5;
UPDATE `spus` SET `calories`=260,`protein_grams`=18,`carbs_grams`=28,`fat_grams`=8,`allergens`='乳制品,坚果',`diet_tags`='HIGH_PROTEIN,VEGETARIAN,GLUTEN_FREE',`goal_tags`='FAT_LOSS,BALANCED' WHERE `id`=6;
UPDATE `spus` SET `calories`=430,`protein_grams`=14,`carbs_grams`=68,`fat_grams`=11,`allergens`='麸质',`diet_tags`='VEGETARIAN',`goal_tags`='BALANCED' WHERE `id`=7;
UPDATE `spus` SET `calories`=520,`protein_grams`=28,`carbs_grams`=46,`fat_grams`=24,`allergens`='麸质,乳制品',`diet_tags`='HIGH_PROTEIN',`goal_tags`='MUSCLE_GAIN,BALANCED' WHERE `id`=8;
UPDATE `spus` SET `calories`=520,`protein_grams`=30,`carbs_grams`=58,`fat_grams`=18,`allergens`='大豆,麸质',`diet_tags`='HIGH_PROTEIN',`goal_tags`='MUSCLE_GAIN,BALANCED' WHERE `id`=9;
UPDATE `spus` SET `calories`=380,`protein_grams`=26,`carbs_grams`=34,`fat_grams`=14,`allergens`='乳制品',`diet_tags`='HIGH_PROTEIN,GLUTEN_FREE',`goal_tags`='BALANCED' WHERE `id`=10;
UPDATE `spus` SET `calories`=8,`protein_grams`=0,`carbs_grams`=2,`fat_grams`=0,`allergens`=NULL,`diet_tags`='VEGETARIAN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE',`goal_tags`='BALANCED' WHERE `id`=11;
UPDATE `spus` SET `calories`=420,`protein_grams`=18,`carbs_grams`=56,`fat_grams`=12,`allergens`='大豆,麸质',`diet_tags`='VEGETARIAN',`goal_tags`='BALANCED' WHERE `id`=12;

-- M6 今日菜单种子（当天有效，截止当天 23:59，方便任意时间演示）
INSERT INTO `daily_menus` (`id`, `shop_id`, `menu_date`, `cutoff_at`, `pickup_note`, `published`, `created_at`, `updated_at`)
VALUES (1, 1, CURDATE(), TIMESTAMP(CURDATE(), '23:59:59'), '今日 23:59 前下单 · 到店自提 12:00—13:00', b'1', NOW(6), NOW(6));
INSERT INTO `daily_menus` (`id`, `shop_id`, `menu_date`, `cutoff_at`, `pickup_note`, `published`, `created_at`, `updated_at`)
VALUES (2, 2, CURDATE(), TIMESTAMP(CURDATE(), '23:59:59'), '暖谷食堂 · 今日 23:59 前下单 · 到店自提 12:00—13:00', b'1', NOW(6), NOW(6));
INSERT INTO `daily_menu_items` (`menu_id`, `spu_id`, `quota`, `sold_count`, `sort_order`) VALUES
(1, 1, 30, 0, 1),
(1, 2, 20, 0, 2),
(1, 3, 20, 0, 3),
(1, 5, 18, 0, 4),
(1, 6, 15, 0, 5),
(1, 8, 25, 0, 6),
(2, 9, 20, 0, 1),
(2, 10, 18, 0, 2),
(2, 11, 30, 0, 3),
(2, 12, 16, 0, 4);
