# Start the Smart Meeting desktop app (starts project MySQL 3307 first).
param([string]$Demo = "")
$ErrorActionPreference = "Stop"
& (Join-Path $PSScriptRoot "start-mysql.ps1")
Set-Location (Split-Path -Parent $PSScriptRoot)
if ($Demo) {
    & mvn -q javafx:run "-Djavafx.args=--demo=$Demo"
} else {
    & mvn -q javafx:run
}