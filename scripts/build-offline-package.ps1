$ErrorActionPreference = 'Stop'

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir '..')
$FrontendDir = Join-Path $RepoRoot 'frontend'
$BackendDir = Join-Path $RepoRoot 'backend'
$BackendStaticDir = Join-Path $BackendDir 'src\main\resources\static'
$DistDir = Join-Path $RepoRoot 'dist'
$PackageDir = Join-Path $DistDir 'lightweight-ecommerce-offline'
$JreDir = Join-Path $PackageDir 'jre'
$ZipPath = Join-Path $DistDir 'lightweight-ecommerce-windows-offline.zip'

$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)

function Write-WinTextFile {
    param(
        [string]$Path,
        [string]$Content
    )
    $Normalized = ($Content -replace "`r?`n", "`r`n")
    [System.IO.File]::WriteAllText($Path, $Normalized, $Utf8NoBom)
}

Write-Host '=================================================='
Write-Host '  Lightweight E-Commerce Windows Offline Builder  '
Write-Host '=================================================='

# 1. Check required tools
$JlinkCmd = Get-Command 'jlink' -ErrorAction SilentlyContinue
if (-not $JlinkCmd) {
    throw 'jlink not found in PATH. Please install JDK 21 and ensure JAVA_HOME\bin is in PATH.'
}

$NodeCmd = Get-Command 'node' -ErrorAction SilentlyContinue
if (-not $NodeCmd) {
    throw 'node not found in PATH. Please install Node.js 20+.'
}

# 2. Build frontend
Write-Host '[1/5] Building frontend production bundle...'
Push-Location $FrontendDir
try {
    if (-not (Test-Path (Join-Path $FrontendDir 'node_modules'))) {
        & npm ci
        if ($LASTEXITCODE -ne 0) { throw "npm ci failed with exit code $LASTEXITCODE" }
    }
    & npm run build
    if ($LASTEXITCODE -ne 0) { throw "npm run build failed with exit code $LASTEXITCODE" }
}
finally {
    Pop-Location
}

$FrontendDist = Join-Path $FrontendDir 'dist'
if (-not (Test-Path $FrontendDist)) {
    throw "Frontend build output not found at $FrontendDist"
}

# 3. Copy frontend dist to backend static temporarily and build fat JAR
Write-Host '[2/5] Packaging Spring Boot fat JAR with embedded frontend...'
$StaticExistedBefore = Test-Path $BackendStaticDir
try {
    if ($StaticExistedBefore) {
        Remove-Item -Recurse -Force $BackendStaticDir
    }
    New-Item -ItemType Directory -Force -Path $BackendStaticDir | Out-Null
    Copy-Item -Recurse -Force (Join-Path $FrontendDist '*') $BackendStaticDir

    Push-Location $BackendDir
    try {
        & .\mvnw.cmd -B package -DskipTests
        if ($LASTEXITCODE -ne 0) { throw "mvnw package failed with exit code $LASTEXITCODE" }
    }
    finally {
        Pop-Location
    }
}
finally {
    if (Test-Path $BackendStaticDir) {
        Remove-Item -Recurse -Force $BackendStaticDir
    }
}

$JarFile = Get-ChildItem -Path (Join-Path $BackendDir 'target') -Filter 'ec-platform-*.jar' |
    Where-Object { -not $_.Name.EndsWith('.original') } |
    Select-Object -First 1

if (-not $JarFile) {
    throw 'Built Spring Boot fat JAR was not found under backend\target.'
}

# 4. Prepare offline directory and build slim JRE via jlink
Write-Host '[3/5] Preparing package directory and building slim JRE 21...'
if (Test-Path $PackageDir) {
    Remove-Item -Recurse -Force $PackageDir
}
New-Item -ItemType Directory -Force -Path $PackageDir | Out-Null

$Modules = @(
    'java.base',
    'java.desktop',
    'java.logging',
    'java.xml',
    'java.sql',
    'java.naming',
    'java.management',
    'java.instrument',
    'java.security.jgss',
    'java.net.http',
    'jdk.unsupported',
    'jdk.crypto.ec'
) -join ','

& jlink `
    --add-modules $Modules `
    --strip-debug `
    --no-man-pages `
    --no-header-files `
    --compress=zip-6 `
    --output $JreDir

if ($LASTEXITCODE -ne 0) {
    throw "jlink failed with exit code $LASTEXITCODE"
}

Copy-Item -Force $JarFile.FullName (Join-Path $PackageDir 'app.jar')

# 5. Generate startup, stop, and README scripts
Write-Host '[4/5] Generating Windows launcher scripts and instructions...'

$StartBat = @'
@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo ==================================================
echo   轻食商城 · 零依赖离线演示版
echo ==================================================
echo.

if not exist ".\jre\bin\java.exe" (
  echo [错误] 未找到内置运行环境 jre\bin\java.exe，请确认压缩包已完整解压。
  pause
  exit /b 1
)

if not exist ".\app.jar" (
  echo [错误] 未找到程序文件 app.jar，请确认压缩包已完整解压。
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "try { if((Invoke-WebRequest 'http://127.0.0.1:8080/api/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200){exit 0} } catch {}; exit 1"
if not errorlevel 1 (
  echo [提示] 检测到 8080 端口上的轻食商城服务已在运行，直接为您打开浏览器。
  start "" "http://localhost:8080"
  goto :accounts
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "if(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue){exit 0}else{exit 1}"
if not errorlevel 1 (
  echo [错误] 本机 8080 端口已被其他程序占用。
  echo        请先关闭占用 8080 端口的程序（或先执行 停止系统.bat）后再重试。
  pause
  exit /b 1
)

echo [1/2] 正在后台启动轻食商城服务 (http://localhost:8080) ...
start "轻食商城演示服务 (8080)" /min cmd /c ".\jre\bin\java.exe -Djava.awt.headless=true -Dspring.profiles.active=demo -jar app.jar"

echo [2/2] 正在等待服务就绪 (首次启动需初始化数据，约 5~15 秒) ...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$end=(Get-Date).AddSeconds(90); while((Get-Date) -lt $end){ try{ if((Invoke-WebRequest 'http://127.0.0.1:8080/api/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200){ exit 0 } }catch{}; Start-Sleep -Seconds 2 }; exit 1"
if errorlevel 1 (
  echo [警告] 服务启动超时，请检查最小化的服务窗口日志，或稍候手动访问 http://localhost:8080
  pause
  exit /b 1
)

echo [完成] 服务已就绪，正在打开默认浏览器...
start "" "http://localhost:8080"

:accounts
echo.
echo ==================================================
echo   默认演示账号（仅用于演示，禁止用于生产）
echo ==================================================
echo   消费者    : consumer  / Consumer@123
echo   商家 1号  : merchant  / Merchant@123  (轻食小铺)
echo   商家 2号  : merchant2 / Merchant@123  (暖谷食堂)
echo   管理员    : admin     / Admin@123
echo.
echo   访问地址  : http://localhost:8080
echo   停止服务  : 双击 停止系统.bat
echo   数据目录  : .\data 与 .\uploads
echo ==================================================
echo.
pause
endlocal
'@

$StopBat = @'
@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo ==================================================
echo   正在停止轻食商城本地演示服务 (端口 8080)
echo ==================================================
echo.

powershell -NoProfile -ExecutionPolicy Bypass -Command "$procIds = @(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique); if(-not $procIds -or $procIds.Count -eq 0){ Write-Host '[提示] 未检测到正在监听 8080 端口的服务。'; exit 0 }; foreach($pidItem in $procIds){ try { $proc = Get-Process -Id $pidItem -ErrorAction SilentlyContinue; if($proc){ Stop-Process -Id $pidItem -Force; Write-Host ('[完成] 已停止进程 ' + $proc.ProcessName + ' (PID=' + $pidItem + ')') } } catch { Write-Host ('[警告] 停止 PID=' + $pidItem + ' 失败: ' + $_) } }"

echo.
pause
endlocal
'@

$UsageTxt = @'
==================================================
  轻食商城 · Windows 零依赖离线演示包使用说明
==================================================

一、运行环境要求
  - Windows 10 / Windows 11 (64位)
  - 无需安装 Java、Node.js、MySQL 或 Docker，解压即用。

二、快速启动步骤
  1. 将压缩包完整解压到任意不含特殊权限限制的目录（例如桌面或 D:\ec-demo）。
     注意：请勿直接在压缩软件内双击运行，必须先全部解压。
  2. 双击运行「启动系统.bat」。
  3. 等待约 5~15 秒，系统自动初始化演示数据并检测 8080 端口就绪后，
     会自动打开默认浏览器访问：http://localhost:8080
  4. 如需关闭服务，双击运行「停止系统.bat」即可。

三、默认演示账号（两家店铺）
  - 消费者    ：consumer  / Consumer@123
  - 商家 1号  ：merchant  / Merchant@123   （轻食小铺，默认 12 道菜 / 今日菜单 10 道）
  - 商家 2号  ：merchant2 / Merchant@123   （暖谷食堂，默认 10 道菜 / 今日菜单 8 道）
  - 平台管理员：admin     / Admin@123

四、数据持久化与重置
  - 系统运行产生的数据库文件保存在同级 data\ 目录，上传图片保存在 uploads\ 目录。
  - 若希望清空自己测试产生的订单并恢复初始演示数据：
    1) 先双击「停止系统.bat」；
    2) 删除同级 data\ 和 uploads\ 文件夹；
    3) 再次双击「启动系统.bat」即可重建干净演示库。

五、常见问题排查
  1. 提示「8080 端口已被占用」：
     可能本机已运行其他 Web 服务或上一次演示服务尚未退出。
     可先双击「停止系统.bat」，或关闭占用 8080 端口的程序后再启动。
  2. Windows Defender / 杀毒软件拦截：
     若出现安全弹窗提示未知发布者，点击“更多信息 -> 仍要运行”即可。
  3. 浏览器打开后空白或提示连接失败：
     请查看任务栏中最小化的“轻食商城演示服务 (8080)”窗口，等待其输出启动完成日志后刷新页面。
'@

Write-WinTextFile -Path (Join-Path $PackageDir '启动系统.bat') -Content $StartBat
Write-WinTextFile -Path (Join-Path $PackageDir '停止系统.bat') -Content $StopBat
Write-WinTextFile -Path (Join-Path $PackageDir '使用说明.txt') -Content $UsageTxt

# 6. Compress archive
Write-Host '[5/5] Creating zip archive...'
if (Test-Path $ZipPath) {
    Remove-Item -Force $ZipPath
}
Compress-Archive -Path $PackageDir -DestinationPath $ZipPath -Force

$ZipInfo = Get-Item $ZipPath
$SizeMb = [math]::Round($ZipInfo.Length / 1MB, 2)
Write-Host "[DONE] Package created: $ZipPath ($SizeMb MB)"
