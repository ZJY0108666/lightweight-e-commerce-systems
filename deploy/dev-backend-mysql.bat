@echo off
cd /d "%~dp0..\backend"
if not exist "src\main\resources\application-local.yml" (
  echo Missing src\main\resources\application-local.yml
  echo See db\README.md for MySQL setup.
  exit /b 1
)
set SPRING_PROFILES_ACTIVE=mysql,local
call mvnw.cmd spring-boot:run
