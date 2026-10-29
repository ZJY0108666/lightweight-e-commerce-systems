@echo off
setlocal
cd /d "%~dp0.."
if "%~1"=="" (
  echo Usage: deploy\restore-mysql.bat backups\your-backup.sql
  exit /b 1
)
if not exist "%~1" (
  echo Backup file not found: %~1
  exit /b 1
)

echo This will overwrite tables in MySQL database ec_platform.
set /p MYSQL_ROOT_PASSWORD=MySQL root password:
if "%MYSQL_ROOT_PASSWORD%"=="" (
  echo Cancelled: password is required.
  exit /b 1
)

set MYSQL_PWD=%MYSQL_ROOT_PASSWORD%
mysql -h 127.0.0.1 -P 3306 -u root ec_platform < "%~1"
if errorlevel 1 goto :fail
set MYSQL_PWD=
echo Restore completed from: %~1
exit /b 0

:fail
set MYSQL_PWD=
echo Restore failed. Check MySQL service, root password and backup file.
exit /b 1
