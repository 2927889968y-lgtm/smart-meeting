# 启动项目专用 MySQL 实例（端口 3307，数据目录 <runtime>\mysql\data）
# 可通过环境变量覆盖：SM_RUNTIME（runtime 目录）、SM_MYSQL_BIN（mysqld.exe 所在目录）
$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot

function Find-Runtime {
    if ($env:SM_RUNTIME -and (Test-Path (Join-Path $env:SM_RUNTIME "mysql\my.ini"))) { return $env:SM_RUNTIME }
    $parent = Split-Path -Parent $repoRoot
    foreach ($c in @((Join-Path $repoRoot "runtime"), (Join-Path $parent "runtime"), "D:\doubaowork\面向对象\2026-12-11_智能会议系统\runtime")) {
        if ($c -and (Test-Path (Join-Path $c "mysql\my.ini"))) { return $c }
    }
    throw "未找到 runtime\mysql\my.ini。请设置环境变量 SM_RUNTIME 指向 runtime 目录。"
}

function Find-MySqlBin {
    if ($env:SM_MYSQL_BIN -and (Test-Path (Join-Path $env:SM_MYSQL_BIN "mysqld.exe"))) { return $env:SM_MYSQL_BIN }
    $cmd = Get-Command mysqld.exe -ErrorAction SilentlyContinue
    if ($cmd) { return (Split-Path -Parent $cmd.Source) }
    foreach ($c in @("D:\MySQL\MySQL Server 8.0\bin", "C:\Program Files\MySQL\MySQL Server 8.0\bin")) {
        if (Test-Path (Join-Path $c "mysqld.exe")) { return $c }
    }
    throw "未找到 mysqld.exe。请安装 MySQL 8.0 或设置环境变量 SM_MYSQL_BIN。"
}

$runtime = Find-Runtime
$bin = Find-MySqlBin
$myIni = Join-Path $runtime "mysql\my.ini"
$port = 3307
$mysqladmin = Join-Path $bin "mysqladmin.exe"
$mysqld = Join-Path $bin "mysqld.exe"

$ready = $false
try {
    & $mysqladmin -h 127.0.0.1 -P $port -u root ping 2>$null | Out-Null
    $ready = ($LASTEXITCODE -eq 0)
} catch { $ready = $false }
if ($ready) {
    Write-Host "MySQL (port $port) 已在运行"
    exit 0
}

Start-Process -FilePath $mysqld -ArgumentList "--defaults-file=`"$myIni`"" -WindowStyle Hidden
for ($i = 0; $i -lt 15; $i++) {
    Start-Sleep -Seconds 1
    try {
        & $mysqladmin -h 127.0.0.1 -P $port -u root ping 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { Write-Host "MySQL (port $port) 启动完成"; exit 0 }
    } catch { }
}
throw "MySQL 在 15 秒内未就绪，请检查 $runtime\mysql\err.log"