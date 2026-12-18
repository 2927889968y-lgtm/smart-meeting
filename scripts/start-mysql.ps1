# Start the project-dedicated MySQL instance on port 3307.
# Optional environment overrides: SM_RUNTIME (runtime dir), SM_MYSQL_BIN (dir containing mysqld.exe)
$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot

function Find-Runtime {
    if ($env:SM_RUNTIME -and (Test-Path (Join-Path $env:SM_RUNTIME "mysql\my.ini"))) { return $env:SM_RUNTIME }
    $parent = Split-Path -Parent $repoRoot
    foreach ($c in @((Join-Path $repoRoot "runtime"), (Join-Path $parent "runtime"))) {
        if ($c -and (Test-Path (Join-Path $c "mysql\my.ini"))) { return $c }
    }
    $legacyIni = Get-ChildItem "D:\doubaowork\*\2026-12-11_*\runtime\mysql\my.ini" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($legacyIni) { return (Split-Path -Parent (Split-Path -Parent $legacyIni.FullName)) }
    throw "runtime\mysql\my.ini not found. Set SM_RUNTIME to the runtime directory."
}

function Find-MySqlBin {
    if ($env:SM_MYSQL_BIN -and (Test-Path (Join-Path $env:SM_MYSQL_BIN "mysqld.exe"))) { return $env:SM_MYSQL_BIN }
    $cmd = Get-Command mysqld.exe -ErrorAction SilentlyContinue
    if ($cmd) { return (Split-Path -Parent $cmd.Source) }
    foreach ($c in @("D:\MySQL\MySQL Server 8.0\bin", "C:\Program Files\MySQL\MySQL Server 8.0\bin")) {
        if (Test-Path (Join-Path $c "mysqld.exe")) { return $c }
    }
    throw "mysqld.exe not found. Install MySQL 8.0 or set SM_MYSQL_BIN."
}

$runtime = Find-Runtime
$bin = Find-MySqlBin
$mysqlDir = Join-Path $runtime "mysql"
$myIni = Join-Path $mysqlDir "my.ini"
$port = 3307
$mysqladmin = Join-Path $bin "mysqladmin.exe"
$mysqld = Join-Path $bin "mysqld.exe"

if (-not (Test-Path -LiteralPath $myIni)) {
    throw "MySQL config not found: $myIni"
}

$ready = $false
try {
    & $mysqladmin -h 127.0.0.1 -P $port -u root ping 2>$null | Out-Null
    $ready = ($LASTEXITCODE -eq 0)
} catch { $ready = $false }
if ($ready) {
    Write-Host "MySQL (port $port) is already running"
    exit 0
}

# IMPORTANT: do not pass an absolute --defaults-file path containing Chinese characters.
# MySQL on Windows truncates it and aborts with "Failed to open required defaults file".
# Use a relative config name from the mysql directory; my.ini uses datadir=./data too.
Start-Process -FilePath $mysqld -ArgumentList "--defaults-file=my.ini" -WorkingDirectory $mysqlDir -WindowStyle Hidden

for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Seconds 1
    try {
        & $mysqladmin -h 127.0.0.1 -P $port -u root ping 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { Write-Host "MySQL (port $port) started"; exit 0 }
    } catch { }
}

$errFile = Join-Path $mysqlDir "data\err.log"
if (-not (Test-Path -LiteralPath $errFile)) { $errFile = Join-Path $mysqlDir "err.log" }
$tail = ""
if (Test-Path -LiteralPath $errFile) {
    $tail = (Get-Content -LiteralPath $errFile -Tail 20 | Out-String)
}
throw "MySQL was not ready within 30 seconds. Check $errFile`n$tail"