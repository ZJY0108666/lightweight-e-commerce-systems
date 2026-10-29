@echo off
cd /d "%~dp0..\frontend"
set EC_API_TARGET=http://127.0.0.1:8081
echo Starting frontend on http://127.0.0.1:5173 ...
call npm run dev -- --host 127.0.0.1
echo.
echo Frontend stopped. Press any key to close this window.
pause >nul
