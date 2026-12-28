# 停止智慧农业系统的全部业务服务（含 agri-resource / agri-suitability，不影响 Nacos、MySQL 与 RabbitMQ）
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -like "*smart-agri*" } |
    ForEach-Object {
        Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
        Write-Host ("已停止 {0} (PID {1})" -f (($_.CommandLine -split '\\')[-1]), $_.ProcessId)
    }
Write-Host "完成。Nacos 如需停止，执行 C:\Temp\nacos_pkg\nacos\bin\shutdown.cmd" -ForegroundColor Yellow
