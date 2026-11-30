#!/bin/sh
set -eu
APP_PASSWORD="$(cat /run/secrets/incident.db.password)"
export APP_PASSWORD
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" --set=ON_ERROR_STOP=1 <<'SQL'
\getenv app_password APP_PASSWORD
SELECT format('CREATE ROLE incident_app LOGIN PASSWORD %L', :'app_password') \gexec
REVOKE ALL ON DATABASE incident_db FROM PUBLIC;
GRANT CONNECT ON DATABASE incident_db TO incident_app;
ALTER SCHEMA public OWNER TO incident_app;
SQL
