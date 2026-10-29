@echo off
setlocal
echo Stopping backend/frontend demo processes...
powershell -NoProfile -ExecutionPolicy Bypass -Command "Get-CimInstance Win32_Process | Where-Object { ($_.Name -eq 'java.exe' -or $_.Name -eq 'node.exe') -and ($_.CommandLine -like '*lightweight-e-commerce-systems*' -or $_.CommandLine -like '*spring-boot*' -or $_.CommandLine -like '*vite*') } | ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction Stop; Write-Host ('stopped ' + $_.Name + ' pid=' + $_.ProcessId) } catch {} }"
echo Done. MySQL service is left running.
endlocal
