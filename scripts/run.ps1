# 一键启动智能会议系统（先确保 MySQL 3307 运行）
param([string]$Demo = "")
$ErrorActionPreference = "Stop"
& (Join-Path $PSScriptRoot "start-mysql.ps1")
Set-Location (Split-Path -Parent $PSScriptRoot)
if ($Demo) {
    & mvn -q javafx:run "-Djavafx.args=--demo=$Demo"
} else {
    & mvn -q javafx:run
}