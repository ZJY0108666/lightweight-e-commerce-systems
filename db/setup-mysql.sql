-- 在 Navicat / MySQL Workbench 中用 root 连接执行本文件。
-- 步骤：
-- 1. 把下面的 CHANGE_ME_EC_APP_PASSWORD 换成你自己的本地密码；
-- 2. 整段执行；
-- 3. 把同一个密码写进 backend/src/main/resources/application-local.yml（该文件已被 .gitignore 忽略）。
-- 仅用于本地开发/演示，不要用于真实环境。

CREATE DATABASE IF NOT EXISTS ec_platform
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'ec_app'@'localhost' IDENTIFIED BY 'CHANGE_ME_EC_APP_PASSWORD';
CREATE USER IF NOT EXISTS 'ec_app'@'127.0.0.1' IDENTIFIED BY 'CHANGE_ME_EC_APP_PASSWORD';

-- 重复执行时同步密码
ALTER USER 'ec_app'@'localhost' IDENTIFIED BY 'CHANGE_ME_EC_APP_PASSWORD';
ALTER USER 'ec_app'@'127.0.0.1' IDENTIFIED BY 'CHANGE_ME_EC_APP_PASSWORD';

GRANT ALL PRIVILEGES ON ec_platform.* TO 'ec_app'@'localhost';
GRANT ALL PRIVILEGES ON ec_platform.* TO 'ec_app'@'127.0.0.1';
FLUSH PRIVILEGES;

-- 确认账号已创建
SELECT user, host FROM mysql.user WHERE user = 'ec_app';
