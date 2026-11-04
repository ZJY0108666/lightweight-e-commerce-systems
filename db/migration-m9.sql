-- M9 multi-merchant migration (MySQL 8+)
-- Run once on an M8 database after taking a backup.
-- The application validates the schema at startup (ddl-auto: validate).

ALTER TABLE shops
  ADD COLUMN status ENUM('ACTIVE','DISABLED') NOT NULL DEFAULT 'ACTIVE',
  ADD COLUMN status_reason VARCHAR(200) NULL,
  ADD COLUMN status_changed_at DATETIME(6) NULL;

ALTER TABLE shops
  ADD KEY idx_shops_status (status);

-- Add nullable first, backfill the existing shop, then enforce NOT NULL.
-- Do not keep a DEFAULT: a missing shop_id must fail rather than silently land in shop 1.
ALTER TABLE daily_menus
  ADD COLUMN shop_id BIGINT NULL AFTER id;

UPDATE daily_menus
SET shop_id = (SELECT MIN(id) FROM shops)
WHERE shop_id IS NULL;

ALTER TABLE daily_menus
  MODIFY COLUMN shop_id BIGINT NOT NULL;

ALTER TABLE daily_menus
  DROP INDEX uk_daily_menus_date,
  ADD UNIQUE KEY uk_daily_menus_shop_date (shop_id, menu_date),
  ADD CONSTRAINT fk_daily_menus_shop
    FOREIGN KEY (shop_id) REFERENCES shops (id);

ALTER TABLE spus
  ADD KEY idx_spus_shop_status (shop_id, status);

ALTER TABLE orders
  ADD KEY idx_orders_shop_created (shop_id, created_at);

ALTER TABLE after_sales
  ADD KEY idx_after_sales_shop_created (shop_id, created_at);
