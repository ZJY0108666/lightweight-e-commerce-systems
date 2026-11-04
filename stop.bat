@echo off
setlocal
echo Stopping backend/frontend demo processes...
rem Only stop this project's processes (do not touch other Vite/Spring projects).
powershell -NoProfile -ExecutionPolicy Bypass -Command "Get-CimInstance Win32_Process | Where-Object { ($_.Name -eq 'java.exe' -or $_.Name -eq 'node.exe') -and ($_.CommandLine -like '*lightweight-e-commerce-systems*' -or $_.CommandLine -like '*com.ec.platform*') } | ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction Stop; Write-Host ('stopped ' + $_.Name + ' pid=' + $_.ProcessId) } catch {} }"
echo Done. MySQL service is left running.
endlocal
