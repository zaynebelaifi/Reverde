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
$sharedCompose=Join-Path $backend 'docker-compose.yml'
& docker compose -f $sharedCompose up -d --wait resource-db
if($LASTEXITCODE){throw 'Project PostgreSQL could not start on 5432. Keep the separate Windows PostgreSQL service stopped.'}
$previousPassword=$env:INCIDENT_APP_PASSWORD
try {
 $env:INCIDENT_APP_PASSWORD=$password
 $sql=@'
\getenv app_password INCIDENT_APP_PASSWORD
SELECT format('CREATE ROLE incident_app LOGIN PASSWORD %L', :'app_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'incident_app') \gexec
SELECT 'CREATE DATABASE incident_db OWNER incident_app'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'incident_db') \gexec
\connect incident_db
REVOKE ALL ON DATABASE incident_db FROM PUBLIC;
GRANT CONNECT ON DATABASE incident_db TO incident_app;
ALTER SCHEMA public OWNER TO incident_app;
'@
 $sql | & docker compose -f $sharedCompose exec -T -e INCIDENT_APP_PASSWORD resource-db psql -U reverde -d postgres -v ON_ERROR_STOP=1
 if($LASTEXITCODE){throw 'Incident database provisioning failed.'}
} finally {
 if($null -eq $previousPassword){Remove-Item Env:INCIDENT_APP_PASSWORD -ErrorAction SilentlyContinue}
 else {$env:INCIDENT_APP_PASSWORD=$previousPassword}
}
$properties="incident.db.url=jdbc:postgresql://127.0.0.1:5432/incident_db`nincident.db.username=incident_app`nincident.db.password=$password`n"
[IO.File]::WriteAllText($connection,$properties,[Text.UTF8Encoding]::new($false))
$compose=Join-Path $backend 'compose.incident.yml'
if($DatabaseOnly){& docker compose -f $compose up -d pgadmin}
else{& docker compose -f $compose up -d --build}
if($LASTEXITCODE){throw 'Docker startup failed. Check Docker Desktop and compose logs.'}
Write-Output 'PostgreSQL: localhost:5432 / incident_db / incident_app (separate database on the project server)'
Write-Output 'pgAdmin: http://localhost:5050 (ela@example.com)'
Write-Output "Passwords are in $secrets; never commit these files."
