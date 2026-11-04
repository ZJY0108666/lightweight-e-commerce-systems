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

rem Double-click runs without admin rights, but starting the MySQL service needs them.
powershell -NoProfile -ExecutionPolicy Bypass -Command "if((Get-Service MySQL -ErrorAction SilentlyContinue).Status -ne 'Running'){Start-Service MySQL -ErrorAction SilentlyContinue}"
powershell -NoProfile -ExecutionPolicy Bypass -Command "if((Get-Service MySQL -ErrorAction SilentlyContinue).Status -eq 'Running'){exit 0}else{exit 1}"
if errorlevel 1 (
  echo [..] MySQL is stopped. Requesting administrator rights to start it...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "try { Start-Process powershell -Verb RunAs -Wait -WindowStyle Hidden -ArgumentList '-NoProfile','-ExecutionPolicy','Bypass','-Command','Start-Service MySQL -ErrorAction Stop'; exit 0 } catch { exit 1 }"
  if errorlevel 1 (
    echo [ERROR] MySQL could not be started.
    echo         If Windows asked for permission, choose Yes. Otherwise start the MySQL service
    echo         manually ^(Win+R, type services.msc^), then double-click this shortcut again.
    pause
    exit /b 1
  )
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "if((Get-Service MySQL -ErrorAction SilentlyContinue).Status -eq 'Running'){exit 0}else{exit 1}"
if errorlevel 1 (
  echo [ERROR] MySQL service is not running.
  echo         Start it manually ^(Win+R, type services.msc^), then double-click this shortcut again.
  pause
  exit /b 1
)
echo [OK] MySQL service is running.

powershell -NoProfile -ExecutionPolicy Bypass -Command "try { if((Invoke-WebRequest 'http://127.0.0.1:8081/api/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200){exit 0} } catch {}; exit 1"
if errorlevel 1 (
  powershell -NoProfile -ExecutionPolicy Bypass -Command "if(Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue){exit 0}else{exit 1}"
  if errorlevel 1 (
    echo [..] Starting backend on http://127.0.0.1:8081
    start "EC Backend 8081" "%~dp0deploy\start-backend-mysql.bat"
  ) else (
    echo [WARN] Port 8081 is already in use but /api/health is not OK. Not starting a second backend.
  )
) else (
  echo [OK] Backend already running on 8081.
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "try { if((Invoke-WebRequest 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200){exit 0} } catch {}; exit 1"
if errorlevel 1 (
  powershell -NoProfile -ExecutionPolicy Bypass -Command "if(Get-NetTCPConnection -LocalPort 5173 -State Listen -ErrorAction SilentlyContinue){exit 0}else{exit 1}"
  if errorlevel 1 (
    echo [..] Starting frontend on http://127.0.0.1:5173
    start "EC Frontend 5173" "%~dp0deploy\start-frontend.bat"
  ) else (
    echo [WARN] Port 5173 is already in use but the page is not responding. Not starting a second frontend.
  )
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
echo   merchant / Merchant@123   (shop 1)
echo   merchant2 / Merchant@123  (shop 2)
echo   admin    / Admin@123
echo.
echo Stop with: stop.bat
echo Reset data: deploy\reset-demo-mysql.bat
echo.
endlocal
