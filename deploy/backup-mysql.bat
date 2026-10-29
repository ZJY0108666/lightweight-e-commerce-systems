@echo off
setlocal
cd /d "%~dp0.."
if not exist "backups" mkdir "backups"

set BACKUP_FILE=backups\ec_platform_%date:~0,4%%date:~5,2%%date:~8,2%_%time:~0,2%%time:~3,2%%time:~6,2%.sql
set BACKUP_FILE=%BACKUP_FILE: =0%
set /p EC_DB_PASSWORD=MySQL ec_app password:
if "%EC_DB_PASSWORD%"=="" (
  echo Cancelled: password is required.
  exit /b 1
)

set MYSQL_PWD=%EC_DB_PASSWORD%
mysqldump -h 127.0.0.1 -P 3306 -u ec_app --single-transaction --routines --triggers --no-tablespaces --set-gtid-purged=OFF ec_platform > "%BACKUP_FILE%"
if errorlevel 1 goto :fail
set MYSQL_PWD=
echo Backup written: %BACKUP_FILE%
exit /b 0

:fail
set MYSQL_PWD=
echo Backup failed. Check MySQL service and ec_app password.
exit /b 1
