@echo off
cd /d "%~dp0..\backend"
if not exist mvnw.cmd (
  echo [ERROR] mvnw.cmd not found in %CD%
  pause
  exit /b 1
)
set SPRING_PROFILES_ACTIVE=mysql,local
echo Starting backend on http://127.0.0.1:8081 ...
call "%~dp0..\backend\mvnw.cmd" spring-boot:run
echo.
echo Backend stopped. Press any key to close this window.
pause >nul
