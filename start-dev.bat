@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo ==================================================
echo   轻食商城 · 本地源码一键开发环境 (H2 + Vite)
echo ==================================================
echo.

where java >nul 2>nul
if errorlevel 1 (
  echo [错误] 未检测到 Java 环境，请先安装 JDK 21 并配置 PATH。
  echo        下载地址: https://adoptium.net/
  pause
  exit /b 1
)

where node >nul 2>nul
if errorlevel 1 (
  echo [错误] 未检测到 Node.js 环境，请先安装 Node.js 20+ 并配置 PATH。
  echo        下载地址: https://nodejs.org/
  pause
  exit /b 1
)

for /f "tokens=*" %%i in ('java -version 2^>^&1 ^| findstr /i "version"') do echo [环境] Java: %%i
for /f "tokens=*" %%i in ('node -v 2^>nul') do echo [环境] Node: %%i
echo.

if not exist "frontend\node_modules" (
  echo [依赖] 首次运行未发现 frontend\node_modules，正在执行 npm ci ...
  pushd "frontend"
  call npm ci
  if errorlevel 1 (
    popd
    echo [错误] frontend 依赖安装失败，请检查网络或 npm 配置。
    pause
    exit /b 1
  )
  popd
)

echo [1/3] 正在新窗口启动后端服务 (H2 文件库, http://localhost:8080) ...
start "EC Backend Dev (8080)" cmd /k "cd /d ""%~dp0backend"" && .\mvnw.cmd spring-boot:run"

echo [2/3] 正在新窗口启动前端开发服务器 (Vite, http://localhost:5173) ...
start "EC Frontend Dev (5173)" cmd /k "cd /d ""%~dp0frontend"" && npm run dev"

echo [3/3] 正在等待前后端就绪 (最多约 60 秒) ...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$end=(Get-Date).AddSeconds(60); while((Get-Date) -lt $end){ $b=$false; $f=$false; try{$b=((Invoke-WebRequest 'http://127.0.0.1:8080/api/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200)}catch{}; try{$f=((Invoke-WebRequest 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200)}catch{}; if($b -and $f){exit 0}; Start-Sleep -Seconds 2 }; exit 1"
if errorlevel 1 (
  echo [提示] 服务仍在编译或启动中，稍候可手动刷新浏览器访问 http://localhost:5173
) else (
  echo [完成] 前后端服务均已就绪！
)

start "" "http://localhost:5173"

echo.
echo 默认演示账号（仅用于本地演示）:
echo   消费者   : consumer  / Consumer@123
echo   商家 1号 : merchant  / Merchant@123  (轻食小铺)
echo   商家 2号 : merchant2 / Merchant@123  (暖谷食堂)
echo   管理员   : admin     / Admin@123
echo.
echo 前端地址: http://localhost:5173
echo 后端接口: http://localhost:8080/swagger-ui/index.html
echo 关闭两个服务窗口即可停止本地开发服务器。
echo.
endlocal
