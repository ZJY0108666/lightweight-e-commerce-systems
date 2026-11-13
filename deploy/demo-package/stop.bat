@echo off
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$p = Get-CimInstance Win32_Process | Where-Object { $_.CommandLine -like '*app.jar*' -and $_.CommandLine -like '*8090*' }; if ($p) { $p | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }; Write-Host 'Demo server stopped.' } else { Write-Host 'No demo server is running.' }"
pause >nul
