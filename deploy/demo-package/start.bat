@echo off
setlocal
title EC Platform Offline Demo
cd /d "%~dp0"

set "PORT=8090"
set "URL=http://127.0.0.1:%PORT%/"

if not exist "runtime\bin\java.exe" (
  echo [ERROR] runtime not found. Please unzip the full offline package.
  pause
  exit /b 1
)
if not exist "app.jar" (
  echo [ERROR] app.jar not found. Please unzip the full offline package.
  pause
  exit /b 1
)
if not exist "data" mkdir "data"

powershell -NoProfile -ExecutionPolicy Bypass -Command "if (Get-NetTCPConnection -LocalPort %PORT% -State Listen -ErrorAction SilentlyContinue) { exit 1 }"
if errorlevel 1 (
  echo [ERROR] Port %PORT% is already in use. Run stop.bat first.
  pause
  exit /b 1
)

echo.
echo   Light Kitchen offline demo
echo   Waiting for http://127.0.0.1:%PORT%/ ...
echo   First start takes about 5-15 seconds.
echo   Close this window or run stop.bat to stop the server.
echo.

start "" /min powershell -NoProfile -ExecutionPolicy Bypass -Command "$u='%URL%'; for($i=0;$i -lt 180;$i++){ try { if((Invoke-WebRequest ($u+'api/health') -UseBasicParsing -TimeoutSec 1).StatusCode -eq 200) { Start-Sleep -Seconds 1; Start-Process $u; break } } catch {}; Start-Sleep -Milliseconds 500 }"

"runtime\bin\java.exe" -jar "app.jar" --server.port=%PORT% --spring.profiles.active=dev --spring.h2.console.enabled=false --server.address=127.0.0.1
echo.
echo Server stopped. Press any key to close.
pause >nul
