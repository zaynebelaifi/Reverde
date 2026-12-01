param([int]$Port = 8090)
$ErrorActionPreference = 'Stop'
$python = Join-Path $PSScriptRoot '.venv/Scripts/python.exe'
if (!(Test-Path $python)) {
    throw 'Create the Python environment first: python -m venv .venv, then .venv\Scripts\python.exe -m pip install -r requirements.txt'
}
if (Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue) {
    try {
        $identity = Invoke-RestMethod "http://127.0.0.1:$Port/hello" -TimeoutSec 3
        if ($identity.service -eq 'analytics-service' -and $identity.status -eq 'UP') {
            Write-Output "Analytics is already running on $Port."
            return
        }
    } catch { }
    throw "Port $Port is occupied by another process. No process was stopped."
}
$previousPort = $env:SERVER_PORT
$previousHost = $env:SERVICE_HOST
$previousLocation = Get-Location
try {
    $env:SERVER_PORT = [string]$Port
    $env:SERVICE_HOST = '127.0.0.1'
    Set-Location $PSScriptRoot
    & $python -m uvicorn main:app --host 127.0.0.1 --port $Port
    if ($LASTEXITCODE) { throw 'Analytics startup failed. Check its console output.' }
} finally {
    Set-Location $previousLocation
    $env:SERVER_PORT = $previousPort
    $env:SERVICE_HOST = $previousHost
}
