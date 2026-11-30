param([switch]$DatabaseOnly)
$ErrorActionPreference='Stop'
$backend=Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$secrets=Join-Path $backend '.runtime/incident-postgres'
New-Item -ItemType Directory -Force $secrets|Out-Null
foreach($name in @('admin-password','app-password','pgadmin-password')){
 $path=Join-Path $secrets "$name.txt"
 if(!(Test-Path $path)){
  $bytes=New-Object byte[] 32
  $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
  try{$rng.GetBytes($bytes)}finally{$rng.Dispose()}
  [IO.File]::WriteAllText($path,[BitConverter]::ToString($bytes).Replace('-',''))
 }
}
$local=Join-Path ([Environment]::GetFolderPath('UserProfile')) '.reverde'
New-Item -ItemType Directory -Force $local|Out-Null
$connection=Join-Path $local 'incident-db.properties'
if((Test-Path $connection) -and !(Test-Path "$connection.mariadb-backup")){
 Copy-Item -LiteralPath $connection -Destination "$connection.mariadb-backup"
}
$password=[IO.File]::ReadAllText((Join-Path $secrets 'app-password.txt')).Trim()
$properties="incident.db.url=jdbc:postgresql://127.0.0.1:5433/incident_db`nincident.db.username=incident_app`nincident.db.password=$password`n"
[IO.File]::WriteAllText($connection,$properties,[Text.UTF8Encoding]::new($false))
$compose=Join-Path $backend 'compose.incident.yml'
if($DatabaseOnly){& docker compose -f $compose up -d --wait incident-db pgadmin}
else{& docker compose -f $compose up -d --build}
if($LASTEXITCODE){throw 'Docker startup failed. Check Docker Desktop and compose logs.'}
Write-Output 'PostgreSQL: localhost:5433 / incident_db / incident_app'
Write-Output 'pgAdmin: http://localhost:5050 (ela@example.com)'
Write-Output "Passwords are in $secrets; never commit these files."
