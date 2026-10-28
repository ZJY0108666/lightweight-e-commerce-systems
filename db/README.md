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
