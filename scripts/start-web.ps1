# 启动控制台静态页（Vue3 打包产物 web-vue\dist，直连网关 8080）
# 访问 http://127.0.0.1:9090
# 前置：已经执行过 npm run build（在 web-vue 目录），或直接用虚拟机上的 9090
$root = Split-Path -Parent $PSScriptRoot
$web = Join-Path $root "web-vue\dist"
if (-not (Test-Path $web)) {
    Write-Host "缺少 $web，请先在 web-vue 目录执行：npm run build" -ForegroundColor Yellow
    exit 1
}
Set-Location $web
Write-Host "控制台地址：http://127.0.0.1:9090" -ForegroundColor Green
python -m http.server 9090
