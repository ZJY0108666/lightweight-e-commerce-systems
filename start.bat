@echo off
setlocal
cd /d "%~dp0"

echo ============================================
echo  Lightweight E-Commerce - Store Launcher
echo ============================================
echo.

if not exist "backend\src\main\resources\application-local.yml" (
  echo [ERROR] backend\src\main\resources\application-local.yml is missing.
  echo Copy application-local.example.yml, fill the MySQL ec_app password,
  echo then run deploy\reset-demo-mysql.bat once.
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "if((Get-Service MySQL -ErrorAction SilentlyContinue).Status -ne 'Running'){Start-Service MySQL -ErrorAction SilentlyContinue}"
powershell -NoProfile -ExecutionPolicy Bypass -Command "if((Get-Service MySQL -ErrorAction SilentlyContinue).Status -eq 'Running'){exit 0}else{exit 1}"
if errorlevel 1 (
  echo [ERROR] MySQL service is not running.
  echo Right-click start.bat and choose "Run as administrator", or start the MySQL service manually.
  pause
  exit /b 1
)
echo [OK] MySQL service is running.

powershell -NoProfile -ExecutionPolicy Bypass -Command "try { if((Invoke-WebRequest 'http://127.0.0.1:8081/api/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200){exit 0} } catch {}; exit 1"
if errorlevel 1 (
  echo [..] Starting backend on http://127.0.0.1:8081
  start "EC Backend 8081" "%~dp0deploy\start-backend-mysql.bat"
) else (
  echo [OK] Backend already running on 8081.
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "try { if((Invoke-WebRequest 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200){exit 0} } catch {}; exit 1"
if errorlevel 1 (
  echo [..] Starting frontend on http://127.0.0.1:5173
  start "EC Frontend 5173" "%~dp0deploy\start-frontend.bat"
) else (
  echo [OK] Frontend already running on 5173.
)

echo [..] Waiting for backend and frontend...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$end=(Get-Date).AddSeconds(90); while((Get-Date) -lt $end){ $b=$false; $f=$false; try{$b=((Invoke-WebRequest 'http://127.0.0.1:8081/api/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200)}catch{}; try{$f=((Invoke-WebRequest 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200)}catch{}; if($b -and $f){exit 0}; Start-Sleep -Seconds 2 }; exit 1"
if errorlevel 1 (
  echo [WARN] Services are taking longer than expected. Check the two server windows, then open:
  echo        http://127.0.0.1:5173/
) else (
  echo [OK] Backend and frontend are ready.
)
start "" "http://127.0.0.1:5173/"

echo.
echo Accounts:
echo   consumer / Consumer@123
echo   merchant / Merchant@123
echo   admin    / Admin@123
echo.
echo Stop with: stop.bat
echo Reset data: deploy\reset-demo-mysql.bat
echo.
endlocal
