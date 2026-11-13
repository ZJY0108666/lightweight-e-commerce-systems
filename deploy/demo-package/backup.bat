@echo off
cd /d "%~dp0"
if not exist "backups" mkdir "backups"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'; Copy-Item -Recurse -Force 'data' ('backups\data-' + $stamp); Write-Host ('Backup created: backups\data-' + $stamp)"
pause >nul
