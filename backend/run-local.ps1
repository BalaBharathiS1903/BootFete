[CmdletBinding()]
param([ValidateRange(1,65535)][int]$Port = 8080)
$ErrorActionPreference = 'Stop'
$listener = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue |
    Select-Object -First 1
if ($listener) {
    $process = Get-Process -Id $listener.OwningProcess
    Write-Warning "Port $Port is occupied by $($process.ProcessName) (PID $($process.Id)). No second server started."
    Write-Host "Check http://127.0.0.1:$Port/api/public/health or choose a free port using -Port."
    return
}
Push-Location $PSScriptRoot
try {
    & .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=$Port --server.address=127.0.0.1"
    if ($LASTEXITCODE -ne 0) { throw "Spring Boot exited with code $LASTEXITCODE" }
} finally {
    Pop-Location
}
