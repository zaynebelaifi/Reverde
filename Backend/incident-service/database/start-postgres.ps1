param([switch]$DatabaseOnly)
$ErrorActionPreference='Stop'
$backend=Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
& (Join-Path $backend 'scripts/Initialize-Databases.ps1')
if(!$?){throw 'Project database setup failed.'}
$compose=Join-Path $backend 'compose.incident.yml'
if($DatabaseOnly){& docker compose -f $compose up -d pgadmin}
else{& docker compose -f $compose up -d --build}
if($LASTEXITCODE){throw 'Docker startup failed. Check Docker Desktop and compose logs.'}
Write-Output 'PostgreSQL: localhost:5432 / incident_db / incident_app'
Write-Output 'pgAdmin: http://localhost:5050 (ela@example.com)'
Write-Output ('Passwords are in '+(Join-Path $backend '.runtime/incident-postgres')+'; never commit these files.')
