# 一键启动智能会议系统
$ErrorActionPreference = "Stop"
& (Join-Path $PSScriptRoot "start-mysql.ps1")
Set-Location (Split-Path -Parent $PSScriptRoot)
mvn -q javafx:run