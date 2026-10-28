@echo off
echo Stop the backend before running this script.
del /q "%~dp0..\backend\data\ecdb.mv.db" 2>nul
del /q "%~dp0..\backend\data\ecdb.trace.db" 2>nul
echo Demo data reset. Restart the backend to reseed.
