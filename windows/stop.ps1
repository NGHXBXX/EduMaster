# 关闭 EduMaster 后台服务：只结束由 EduMaster.jar 启动的 javaw 进程，不影响其他 Java 程序
$ErrorActionPreference = 'SilentlyContinue'

$targets = Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" |
    Where-Object { $_.CommandLine -like '*EduMaster.jar*' }

if ($targets) {
    foreach ($p in $targets) { Stop-Process -Id $p.ProcessId -Force }
    Write-Host ""
    Write-Host "  EduMaster 已关闭。" -ForegroundColor Green
} else {
    Write-Host ""
    Write-Host "  EduMaster 当前没有在运行。" -ForegroundColor Yellow
}
Write-Host ""
