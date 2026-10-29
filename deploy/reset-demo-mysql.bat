@echo off
setlocal
cd /d "%~dp0.."

echo This will DROP and recreate all tables in the MySQL database ec_platform.
echo Demo data will be reset to: 1 shop, 5 categories, 8 products, 3 demo accounts.
echo.
set /p MYSQL_ROOT_PASSWORD=MySQL root password:
if "%MYSQL_ROOT_PASSWORD%"=="" (
  echo Cancelled: password is required.
  exit /b 1
)

set MYSQL_PWD=%MYSQL_ROOT_PASSWORD%
mysql -h 127.0.0.1 -P 3306 -u root < db\schema.sql
if errorlevel 1 goto :fail
mysql -h 127.0.0.1 -P 3306 -u root < db\seed.sql
if errorlevel 1 goto :fail
set MYSQL_PWD=
echo Demo data reset. Restart the backend with deploy\dev-backend-mysql.bat.
exit /b 0

:fail
set MYSQL_PWD=
echo Reset failed. Check MySQL service, root password and db\schema.sql / db\seed.sql.
exit /b 1
