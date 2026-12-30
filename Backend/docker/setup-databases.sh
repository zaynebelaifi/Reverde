#!/bin/sh
set -eu

# On its first start PostgreSQL restarts once after creating its files, so "healthy" can come a moment too early.
tries=0
until pg_isready -q; do
  tries=$((tries + 1))
  [ "$tries" -lt 60 ] || { echo "PostgreSQL does not answer." >&2; exit 1; }
  sleep 1
done

password_file=/runtime/app-password.txt
if [ ! -s "$password_file" ]; then
  head -c 32 /dev/urandom | od -An -tx1 | tr -d ' \n' > "$password_file"
fi
incident_password=$(tr -d '\r\n' < "$password_file")
printf '%s' "$incident_password" > /secrets/incident.db.password
chmod 644 /secrets/incident.db.password

# The password is set again on every start: a database volume can be older than this folder (new clone, other PC).
create_database() {
  psql -q -v ON_ERROR_STOP=1 -d postgres -v db="$1" -v owner="$2" -v pass="$3" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'owner', :'pass')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'owner') \gexec
ALTER ROLE :"owner" LOGIN PASSWORD :'pass';
SELECT format('CREATE DATABASE %I OWNER %I', :'db', :'owner')
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db') \gexec
SQL
}

create_database incident_db incident_app "$incident_password"
create_database fire_risk_db fire_risk fire_risk_dev
create_database recovery_db recovery_app recovery
create_database volunteer_db reverde reverde
create_database resource_db reverde reverde
echo "Databases are ready."
