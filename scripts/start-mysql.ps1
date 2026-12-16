# 启动项目专用 MySQL 实例（端口 3307，数据目录 runtime/mysql/data）
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$myIni = Join-Path $root "runtime\mysql\my.ini"
$port = 3307
$bin = "D:\MySQL\MySQL Server 8.0\bin\mysqladmin.exe"
$ready = $false
try {
    & $bin -h 127.0.0.1 -P $port -u root ping 2>$null | Out-Null
    $ready = ($LASTEXITCODE -eq 0)
} catch { $ready = $false }
if ($ready) {
    Write-Host "MySQL (port $port) 已在运行"
    exit 0
}
Start-Process -FilePath "D:\MySQL\MySQL Server 8.0\bin\mysqld.exe" -ArgumentList "--defaults-file=`"$myIni`"" -WindowStyle Hidden
Start-Sleep -Seconds 6
& $bin -h 127.0.0.1 -P $port -u root ping
Write-Host "MySQL (port $port) 启动完成"