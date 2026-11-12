-- M10 health profile + review photos (MySQL 8+)
-- Run once on an M9 database after taking a backup.
-- The application validates the schema at startup (ddl-auto: validate).

ALTER TABLE reviews
  ADD COLUMN images VARCHAR(600) NULL AFTER main_image;

CREATE TABLE health_profiles (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  height_cm INT NOT NULL,
  weight_kg DOUBLE NOT NULL,
  goal ENUM('BALANCED','FAT_LOSS','MUSCLE_GAIN') NOT NULL,
  allergens VARCHAR(200) NULL,
  diet_tags VARCHAR(200) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_health_profiles_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
