@echo off
echo Stop the backend before running this script.
echo For the MySQL profile use deploy\reset-demo-mysql.bat instead.
del /q "%~dp0..\backend\data\ecdb.mv.db" 2>nul
del /q "%~dp0..\backend\data\ecdb.trace.db" 2>nul
echo Demo data reset. Restart the backend to reseed.
