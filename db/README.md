# MySQL 本地建库说明

## 账号在哪看

应用账号 `ec_app` 是 MySQL 用户，不在项目代码里，创建后存放在 MySQL 的 `mysql.user` 表。

用 root 登录后查看：

```sql
SELECT user, host FROM mysql.user;
SELECT user, host FROM mysql.user WHERE user = 'ec_app';
```

应用的三个演示账号（消费者/商家/管理员）不在这里，它们在 `README.md` 和登录页里：
`consumer`、`merchant`、`admin`。

## 建号步骤（推荐）

1. 确认 MySQL 服务已启动（Windows 服务名 `MySQL`）。
2. 用 Navicat / MySQL Workbench 的 **root** 连接打开 `db/setup-mysql.sql`。
3. 把脚本里的 `CHANGE_ME_EC_APP_PASSWORD` 替换成本地密码，整段执行。
4. 复制 `backend/src/main/resources/application-local.example.yml` 为
   `backend/src/main/resources/application-local.yml`，填入同一个密码。
5. 用 MySQL profile 启动后端：

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql,local
```

或直接运行 `deploy\dev-backend-mysql.bat`（需要 MySQL 服务已启动）。

应用只授予 `ec_platform` 库权限，不授予全局权限；`application-local.yml` 已被 `.gitignore` 忽略。

## 另一种方式：把 root 密码交给 Claude

如果不想自己在 Navicat 里操作，可以把 root 密码写到本地文件：

```text
C:\Users\Lenovo\Desktop\mysql-root.txt
```

只写密码一行。Claude 读取后创建数据库/用户、写入本地配置，然后删除该文件。
不要把 root 密码直接发在聊天里。

## 最后手段：忘记 root 密码

需要停 MySQL，用 `--skip-grant-tables` 启动并重置 root 密码。这属于系统级改动，
需要你明确同意后才做，不会擅自动手。

## 切库时机

- M0/M1/M2/M3 开发可以继续用 H2，不阻塞。
- M4 验收前切 MySQL，补 `schema.sql` / `seed.sql`，把 `ddl-auto` 改为 `validate`，跑一遍全链路。

## M4：schema / seed / validate（2026-10-29 起）

M4 起 MySQL 表结构由 `db/schema.sql` 管理，JPA 使用 `validate`，不再自动改表。

首次或重置演示数据（需要 MySQL root；脚本会提示输入密码）：

```bat
deploy\reset-demo-mysql.bat
```

手工执行等价于：

```sql
SOURCE db/schema.sql;
SOURCE db/seed.sql;
```

`db/schema.sql` 会创建/重建 `ec_platform` 的 18 张表；`db/seed.sql` 写入 1 个演示店铺、5 个分类、8 个商品、12 个 SKU、3 个演示账号和 1 个默认地址。业务订单、售后、评价、消息和日志不进入 seed，演示时现走流程生成。

启动 MySQL 后端（`application-mysql.yml` 固定 8081，`ddl-auto=validate`）：

```bat
deploy\dev-backend-mysql.bat
```

`application-local.yml` 也必须是 `ddl-auto: validate`；若改了实体，先更新 `db/schema.sql` 再启动。

## 备份 / 恢复（M4 演练）

```bat
deploy\backup-mysql.bat
deploy\restore-mysql.bat backups\your-backup.sql
```

备份脚本用 `ec_app`、`--single-transaction`，输出在 `backups/`（已 gitignore）；恢复脚本用 root 覆盖 `ec_platform`，执行前会提示确认密码。课堂演示前建议先备份再 reset。

M4 实测（2026-10-29）：旧库 11 表备份 16,010 B / 0.08 s；恢复到临时库后 11 表、1 订单、8 商品校验通过，临时库已删除；M4 新库为 18 表。

## 增量迁移说明（M9 → P5）

如果本地或生产使用的是早期版本创建的 MySQL `ec_platform` 库（而非重新执行最新 `db/schema.sql`），请按顺序执行以下增量迁移脚本，以确保 `spring.jpa.hibernate.ddl-auto=validate` 与最新实体完全一致：

1. `db/migration-m9.sql`：多商家与店铺隔离字段。
2. `db/migration-m10.sql`：新增 `health_profiles` 表与 `reviews.images` 列。
3. `db/migration-p1.sql`、`db/migration-p1.1.sql`、`db/migration-p1.2.sql`：商家备餐中心（配方、采购单与截单快照表）。
4. `db/migration-p2.sql`：营养目标订阅表与健康目标扩展。
5. `db/migration-p3.sql`、`db/migration-p3.1.sql`：自提时段容量与订单/订阅取餐码。
6. `db/migration-p4-fix.sql`：为 `orders`、`after_sales`、`addresses`、`order_items`、`users` 补齐高频查询与定时任务索引。
7. `db/migration-p5-opt.sql`：为 `meal_subscriptions` 补充 `unit_price_cents`、`weekly_price_cents`、`paid_at` 计费闭环列。

> 全新部署直接执行 `db/schema.sql` + `db/seed.sql` 即可，已包含上述所有表结构与索引定义。
