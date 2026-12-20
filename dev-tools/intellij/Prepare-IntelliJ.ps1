$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$backend = Join-Path $root 'Backend'
$frontend = Join-Path $root 'Frontend'
function Invoke-Checked([scriptblock]$Command, [string]$Failure) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & $Command; $result = $LASTEXITCODE } finally { $ErrorActionPreference = $previous }
    if ($result -ne 0) { throw $Failure }
}
foreach ($command in @('docker', 'node', 'npm.cmd')) {
    if (!(Get-Command $command -ErrorAction SilentlyContinue)) { throw "Install $command and reopen IntelliJ." }
}
foreach ($listener in @(Get-NetTCPConnection -LocalPort 5432 -State Listen -ErrorAction SilentlyContinue)) {
    $owner = Get-Process -Id $listener.OwningProcess -ErrorAction SilentlyContinue
    if ($owner -and $owner.ProcessName -eq 'postgres') {
        throw 'Windows PostgreSQL is using port 5432. If safe, stop postgresql-x64-16 in Administrator PowerShell first.'
    }
}
Invoke-Checked { docker info --format '{{.ServerVersion}}' } 'Start Docker Desktop first.'
$compose = Join-Path $backend 'docker-compose.yml'
Invoke-Checked { docker compose -f $compose up -d --wait resource-db keycloak } 'PostgreSQL or Keycloak failed to start.'
Invoke-Checked { docker compose -f $compose --profile messaging up -d --wait rabbitmq } 'RabbitMQ failed to start.'
& (Join-Path $backend 'scripts/Initialize-Databases.ps1') -SkipDocker

$missing = $false
foreach ($service in @('recovery-service', 'resource-service', 'volunteer-service')) {
    $file = Join-Path $backend "$service/.env"
    $key = $service.Replace('-service', '').ToUpperInvariant() + '_OAUTH_CLIENT_SECRET'
    if (!(Test-Path $file) -or !(Select-String -LiteralPath $file -Pattern "^$key=.+" -Quiet)) { $missing = $true }
}
if ($missing) {
    $script = Join-Path $backend 'scripts/Configure-RecoverySecurity.cjs'
    if ($env:KEYCLOAK_ADMIN_USER -and $env:KEYCLOAK_ADMIN_PASSWORD) {
        Invoke-Checked { node $script --apply } 'Keycloak setup failed. Check your administrator credentials.'
    } else {
        Invoke-Checked { node $script --apply --local-defaults } 'Set KEYCLOAK_ADMIN_USER and KEYCLOAK_ADMIN_PASSWORD for your local administrator.'
    }
}
$python = Join-Path $backend 'analytics-service/.venv/Scripts/python.exe'
if (!(Test-Path $python)) {
    $venv = Join-Path $backend 'analytics-service/.venv'
    if (Get-Command py.exe -ErrorAction SilentlyContinue) {
        Invoke-Checked { py.exe -3 -m venv $venv } 'Python environment creation failed.'
    } elseif (Get-Command python.exe -ErrorAction SilentlyContinue) {
        Invoke-Checked { python.exe -m venv $venv } 'Python environment creation failed.'
    } else { throw 'Install Python 3.10 or newer.' }
}
Push-Location (Join-Path $backend 'analytics-service')
try {
    $previous = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try { & $python -c 'import main, uvicorn, py_eureka_client' *> $null; $ready = $LASTEXITCODE -eq 0 }
    finally { $ErrorActionPreference = $previous }
    if (!$ready) { Invoke-Checked { & $python -m pip install -r requirements.txt } 'Analytics dependency installation failed.' }
} finally { Pop-Location }
if (!(Test-Path (Join-Path $frontend 'node_modules/@angular/cli/bin/ng.js'))) {
    Push-Location $frontend
    try { Invoke-Checked { npm.cmd ci } 'Frontend dependency installation failed.' } finally { Pop-Location }
}
Write-Output 'Reverde infrastructure and dependencies are ready. Run Reverde - Platform in IntelliJ.'
