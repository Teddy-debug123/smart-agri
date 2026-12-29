# 智慧农业系统 - 一键启动（Windows PowerShell）
# 前置：JDK11/17、MySQL、Nacos（127.0.0.1:8848）、RabbitMQ（127.0.0.1:5672 guest/guest）已启动

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$java = "E:\jdk11\bin\java.exe"
if (-not (Test-Path $java)) { $java = "C:\jdk17\jdk-17.0.21+9\bin\java.exe" }
if (-not (Test-Path $java)) { $java = "java" }
# JDK17 下 MyBatis-Plus 解析 Lambda 需要放开 java.lang.invoke 反射访问
$jvmOpts = @("--add-opens=java.base/java.lang.invoke=ALL-UNNAMED")
$logDir = Join-Path $root "logs"
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

$services = @(
    @{ name = "agri-gateway";     port = 8080 },
    @{ name = "agri-user";        port = 8081 },
    @{ name = "agri-farm";        port = 8082 },
    @{ name = "agri-device";      port = 8083 },
    @{ name = "agri-resource";    port = 8084 },
    @{ name = "agri-alert";       port = 8085 },
    @{ name = "agri-market";      port = 8086 },
    @{ name = "agri-suitability"; port = 8087 },
    @{ name = "agri-stress";      port = 8088 },
    @{ name = "agri-env-forecast"; port = 8089 },
    @{ name = "agri-meteo";       port = 8090 }
)

# 1. 检查 Nacos
try {
    Invoke-WebRequest -Uri "http://127.0.0.1:8848/nacos" -UseBasicParsing -TimeoutSec 3 | Out-Null
    Write-Host "Nacos 已就绪" -ForegroundColor Green
} catch {
    Write-Host "Nacos 未启动，请先执行：C:\Temp\nacos_pkg\nacos\bin\startup.cmd -m standalone" -ForegroundColor Yellow
    exit 1
}

# 2. 逐个启动
foreach ($s in $services) {
    $jar = Join-Path $root "$($s.name)\target\$($s.name)-1.0.0.jar"
    if (-not (Test-Path $jar)) {
        Write-Host "缺少 $jar，请先执行 mvn -DskipTests package" -ForegroundColor Red
        exit 1
    }
    $log = Join-Path $logDir "$($s.name).log"
    Start-Process -FilePath $java -ArgumentList ($jvmOpts + @("-jar", "`"$jar`"")) -RedirectStandardOutput $log -RedirectStandardError "$log.err" -WindowStyle Hidden
    Write-Host "启动 $($s.name) -> 端口 $($s.port)，日志 $log"
    Start-Sleep -Seconds 2
}

# 3. 等待端口
Start-Sleep -Seconds 35
foreach ($s in $services) {
    $ok = Test-NetConnection -ComputerName 127.0.0.1 -Port $s.port -InformationLevel Quiet -WarningAction SilentlyContinue
    $state = if ($ok) { "UP" } else { "DOWN" }
    $color = if ($ok) { "Green" } else { "Red" }
    Write-Host ("{0,-12} {1,-6} {2}" -f $s.name, $s.port, $state) -ForegroundColor $color
}

Write-Host ""
Write-Host "控制台页面：scripts\start-web.ps1 启动后访问 http://127.0.0.1:9090"
