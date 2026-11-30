"""One-time, non-destructive import into an empty Docker PostgreSQL incident_db."""
from pathlib import Path
import base64
import datetime
import json
import os
import subprocess

backend = Path(__file__).resolve().parents[2]
runtime = backend / ".runtime" / "incident-postgres"
runtime.mkdir(parents=True, exist_ok=True)
columns = {
    "fire_incidents": ["id", "forest_zone_id", "fire_date", "latitude", "longitude", "status"],
    "damage_assessments": ["id", "incident_id", "burned_area_ha", "severity", "notes"],
}
queries = ["START TRANSACTION WITH CONSISTENT SNAPSHOT;"]
for table, fields in columns.items():
    fields_sql = ",".join(f"'{field}',{field}" for field in fields)
    queries.append(f"SELECT JSON_OBJECT('table','{table}','row',JSON_OBJECT({fields_sql})) FROM incident_db.{table} ORDER BY id;")
queries.append("COMMIT;")
client = os.getenv("XAMPP_MYSQL", "C:/xampp/mysql/bin/mysql.exe")
arguments = [client, "--no-defaults", "--protocol=TCP", "--host=127.0.0.1", "--user=root",
             "--default-character-set=utf8mb4", "--batch", "--raw", "--skip-column-names"]
if not os.getenv("MYSQL_PWD"):
    arguments.append("--skip-password")
result = subprocess.run(arguments, input="\n".join(queries), capture_output=True, text=True, encoding="utf-8", check=True)
data = {table: [] for table in columns}
for line in result.stdout.splitlines():
    record = json.loads(line)
    data[record["table"]].append(record["row"])
stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
backup = runtime / f"mariadb-backup-{stamp}.json"
backup.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
encoded = base64.b64encode(json.dumps(data).encode("utf-8")).decode("ascii")
schema = (backend / "incident-service/src/main/resources/schema.sql").read_text()
sql = "BEGIN;\nSET ROLE incident_app;\n" + schema + "\n"
sql += "LOCK TABLE fire_incidents, damage_assessments IN ACCESS EXCLUSIVE MODE;\n"
sql += "DO $$ BEGIN IF EXISTS(SELECT 1 FROM fire_incidents) OR EXISTS(SELECT 1 FROM damage_assessments) THEN RAISE EXCEPTION 'Target contains data; refusing to overwrite'; END IF; END $$;\n"
for table, fields in columns.items():
    names = ",".join(fields)
    sql += f"INSERT INTO {table} ({names}) SELECT {names} FROM json_populate_recordset(NULL::{table}, convert_from(decode('{encoded}','base64'),'UTF8')::json->'{table}');\n"
    sql += f"SELECT setval(pg_get_serial_sequence('{table}','id'),COALESCE(MAX(id),1),COUNT(*)>0) FROM {table};\n"
sql += "COMMIT;\n"
subprocess.run(["docker", "compose", "-f", str(backend / "compose.incident.yml"), "exec", "-T",
                "incident-db", "psql", "-U", "postgres", "-d", "incident_db", "-v", "ON_ERROR_STOP=1"],
               input=sql, text=True, encoding="utf-8", check=True)
print(f"Backup retained at {backup}")
for table, rows in data.items():
    print(f"Imported {len(rows)} {table} records; MariaDB source was left unchanged.")
