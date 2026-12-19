param([switch]$SkipDatabase, [switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$backend = Join-Path $root 'Backend'
$frontend = Join-Path $root 'Frontend'
$runtime = Join-Path $backend '.runtime/platform'
$frontendManifest = Join-Path $runtime 'frontend.json'
$backendManifest = Join-Path $backend '.runtime/stack-0/processes.json'

function Assert-CommandAvailable([string]$Name) {
    if (!(Get-Command $Name -ErrorAction SilentlyContinue)) { throw "Missing $Name. Install it and reopen PowerShell." }
}
function Invoke-NativeChecked([scriptblock]$Command, [string]$Failure) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & $Command; $code = $LASTEXITCODE } finally { $ErrorActionPreference = $previous }
    if ($code -ne 0) { throw $Failure }
}
function Test-ServiceReady([string]$Url) {
    try { $null = Invoke-WebRequest -UseBasicParsing -Uri $Url -TimeoutSec 3; return $true } catch { return $false }
}

if ((Test-Path $backendManifest) -or (Test-Path $frontendManifest)) {
    throw 'A managed platform session is already recorded. Run stop-all.bat first.'
}
foreach ($port in @(4200, 8761, 8081, 8082, 8083, 8084, 8085, 8086, 8090, 18080)) {
    if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
        throw "Port $port is already in use. Stop the corresponding IntelliJ or terminal instance first."
    }
}
# A Windows PostgreSQL listener can intercept connections even when Docker shows 5432 published.
foreach ($listener in @(Get-NetTCPConnection -LocalPort 5432 -State Listen -ErrorAction SilentlyContinue)) {
    $owner = Get-Process -Id $listener.OwningProcess -ErrorAction SilentlyContinue
    if ($owner -and $owner.ProcessName -eq 'postgres') {
        throw 'Windows PostgreSQL is listening on 5432. If it is safe to stop, stop the postgresql-x64-16 service in Administrator PowerShell before starting Reverde.'
    }
}
Assert-CommandAvailable 'docker'
Assert-CommandAvailable 'node'
Assert-CommandAvailable 'npm.cmd'
if (!$env:JAVA_HOME -or !(Test-Path "$env:JAVA_HOME/bin/javac.exe")) {
    $java = Get-Command java.exe -ErrorAction SilentlyContinue
    $candidates = @()
    if ($java) { $candidates += (Split-Path (Split-Path $java.Source -Parent) -Parent) }
    foreach ($base in @('C:\Program Files\Java', 'C:\Program Files\Eclipse Adoptium', (Join-Path $env:USERPROFILE '.jdks'))) {
        if (Test-Path $base) { $candidates += @(Get-ChildItem -LiteralPath $base -Directory | Sort-Object Name -Descending | ForEach-Object FullName) }
    }
    foreach ($candidate in $candidates) {
        if (Test-Path "$candidate/bin/javac.exe") {
            $version = & "$candidate/bin/javac.exe" -version 2>&1 | Out-String
            if ($version -match 'javac\s+(\d+)' -and [int]$matches[1] -ge 17) { $env:JAVA_HOME = $candidate; break }
        }
    }
    if (!$env:JAVA_HOME -or !(Test-Path "$env:JAVA_HOME/bin/javac.exe")) { throw 'Install JDK 17 or newer and set JAVA_HOME.' }
}
Invoke-NativeChecked { docker info --format '{{.ServerVersion}}' } 'Start Docker Desktop and try again.'
$python = Join-Path $backend 'analytics-service/.venv/Scripts/python.exe'
if (!(Test-Path $python)) {
    $venv = Join-Path $backend 'analytics-service/.venv'
    if (Get-Command py.exe -ErrorAction SilentlyContinue) {
        Invoke-NativeChecked { py.exe -3 -m venv $venv } 'Could not create the Python environment.'
    } elseif (Get-Command python.exe -ErrorAction SilentlyContinue) {
        Invoke-NativeChecked { python.exe -m venv $venv } 'Could not create the Python environment.'
    } else { throw 'Install Python 3.10 or newer to run Analytics.' }
}
$previous = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
Push-Location (Join-Path $backend 'analytics-service')
try { & $python -c 'import main, uvicorn, py_eureka_client' *> $null; $pythonReady = $LASTEXITCODE -eq 0 }
finally { Pop-Location; $ErrorActionPreference = $previous }
if (!$pythonReady) {
    Invoke-NativeChecked { & $python -m pip install -r (Join-Path $backend 'analytics-service/requirements.txt') } 'Analytics dependency installation failed.'
}
$ng = Join-Path $frontend 'node_modules/@angular/cli/bin/ng.js'
if (!(Test-Path $ng)) {
    Push-Location $frontend
    try { Invoke-NativeChecked { npm.cmd ci } 'Frontend dependency installation failed.' } finally { Pop-Location }
}
New-Item -ItemType Directory -Force -Path $runtime | Out-Null

# The service-account secrets are created only when missing. Existing accounts are preserved.
$missingSecrets = $false
foreach ($service in @('recovery-service', 'resource-service', 'volunteer-service')) {
    $file = Join-Path $backend "$service/.env"
    $key = $service.Replace('-service', '').ToUpperInvariant() + '_OAUTH_CLIENT_SECRET'
    if (!(Test-Path $file) -or !(Select-String -LiteralPath $file -Pattern "^$key=.+" -Quiet)) { $missingSecrets = $true }
}
if ($missingSecrets) {
    Write-Output 'Preparing local Keycloak service accounts.'
    $compose = Join-Path $backend 'docker-compose.yml'
    Invoke-NativeChecked { docker compose -f $compose up -d --wait keycloak } 'Keycloak could not start.'
    $provision = Join-Path $backend 'scripts/Configure-RecoverySecurity.cjs'
    if ($env:KEYCLOAK_ADMIN_USER -and $env:KEYCLOAK_ADMIN_PASSWORD) {
        Invoke-NativeChecked { node $provision --apply } 'Keycloak setup failed. Check the administrator credentials.'
    } else {
        Invoke-NativeChecked { node $provision --apply --local-defaults } 'Keycloak setup failed. Set KEYCLOAK_ADMIN_USER and KEYCLOAK_ADMIN_PASSWORD for your local administrator.'
    }
}

$backendStarted = $false
try {
    $options = @{}
    if ($SkipDatabase) { $options.SkipDatabase = $true }
    if ($SkipBuild) { $options.SkipBuild = $true }
    Write-Output 'Starting backend, database, Keycloak and RabbitMQ. First build can take several minutes.'
    & (Join-Path $backend 'scripts/Start-Reverde.ps1') @options
    $backendStarted = $true
    # Process creation alone does not establish that Spring or Uvicorn started successfully.
    $services = @(
        @('forest-biodiversity-service', 8081), @('fire-risk-service', 8082),
        @('incident-service', 8083), @('recovery-service', 8084),
        @('volunteer-service', 8085), @('resource-service', 8086), @('analytics-service', 8090)
    )
    $deadline = (Get-Date).AddSeconds(150)
    do {
        $pending = @($services | Where-Object { !(Test-ServiceReady "http://localhost:$($_[1])/hello") })
        if (!$pending.Count) { break }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)
    if ($pending.Count) {
        $names = ($pending | ForEach-Object { $_[0] }) -join ', '
        throw "Services did not become ready: $names. Check $backend/.runtime/stack-0/*.log."
    }
    $node = (Get-Command node.exe).Source
    $process = Start-Process -FilePath $node -ArgumentList @(('"' + $ng + '"'), 'serve', 'web.APP', '--host', 'localhost', '--port', '4200') -WorkingDirectory $frontend -WindowStyle Hidden -RedirectStandardOutput (Join-Path $runtime 'frontend.log') -RedirectStandardError (Join-Path $runtime 'frontend-error.log') -PassThru
    @{ Id = $process.Id; Started = $process.StartTime.ToUniversalTime().ToString('o') } | ConvertTo-Json | Set-Content $frontendManifest
    $ready = $false
    for ($i = 0; $i -lt 120; $i++) {
        if ($process.HasExited) { throw "Frontend stopped. See $runtime/frontend-error.log" }
        if ((Test-ServiceReady 'http://localhost:4200/') -and (Test-ServiceReady 'http://localhost:18080/actuator/health')) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw "Frontend or Gateway is not ready. See logs under $backend/.runtime." }
    Write-Output 'Frontend: http://localhost:4200/'
    Write-Output 'Gateway Swagger: http://localhost:18080/swagger-ui.html'
    Write-Output 'Eureka: http://localhost:8761/'
    Write-Output 'Keycloak: http://localhost:8180/'
    Write-Output 'Services may need a little longer to register. Run Backend\test-all.ps1 to check routes.'
    Write-Output 'Use stop-all.bat to stop the managed applications. Docker infrastructure stays running.'
} catch {
    if ($backendStarted) { & (Join-Path $root 'Stop-Reverde-Platform.ps1') }
    throw
}
