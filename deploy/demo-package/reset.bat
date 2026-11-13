@echo off
cd /d "%~dp0"
echo Stopping server and clearing local demo data...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$p = Get-CimInstance Win32_Process | Where-Object { $_.CommandLine -like '*app.jar*' -and $_.CommandLine -like '*8090*' }; if ($p) { $p | ForEach-Object { Stop-Process -Id $_.ProcessId -Force } }"
powershell -NoProfile -Command "Start-Sleep -Seconds 2"
if exist "data" rmdir /s /q "data"
mkdir "data"
echo.
echo Data cleared. Start again to reseed the demo.
pause >nul
