@echo off
cd /d "%~dp0..\backend"
if not exist "src\main\resources\application-local.yml" (
  echo Missing src\main\resources\application-local.yml
  echo See db\README.md for MySQL setup.
  exit /b 1
)
set SPRING_PROFILES_ACTIVE=mysql,local
echo MySQL profile runs on http://127.0.0.1:8081 (schema managed by db/schema.sql, ddl-auto=validate).
call mvnw.cmd spring-boot:run
