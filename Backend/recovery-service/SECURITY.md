# Recovery authentication and service access

Recovery validates Keycloak access tokens using the realm issuer, public signing keys and the `recovery-service` audience. The Gateway also checks application tokens on protected Recovery routes. Swagger documentation and `/hello` remain public.

## Access rules

| Caller | Recovery access |
| --- | --- |
| `reverde-app` with `ADMIN` realm role | All Recovery operations |
| `reverde-app` with `OFFICER` realm role | All Recovery operations except DELETE |
| `resource-service` or `volunteer-service` client | GET `/projects/{uuid}` only |
| Other clients or roles | Denied |

Recovery obtains a short-lived client-credentials token to read Incident data. Incident validates the token and its `incident-service` audience on `/api/incidents/**` GET requests. Resource and Volunteer each use their own client credentials to verify a Recovery project. The existing RabbitMQ event path is separate from these authenticated HTTP calls.

## Local setup

Start the local Keycloak instance and ensure the `reverde` realm and `reverde-app` client exist. From the repository root run the provisioning script with an authorized Keycloak administrator account. The script creates missing service clients, adds audience mappers, and writes their secrets to ignored service `.env` files. It preserves existing client secrets. For the default development admin only, use

```powershell
node .\Backend\scripts\Configure-RecoverySecurity.cjs --apply --local-defaults
```

For a different administrator, set `KEYCLOAK_ADMIN_USER` and `KEYCLOAK_ADMIN_PASSWORD` in the current environment and run with `--apply`. Never commit `.env` files or copy tokens into logs. Assign the `OFFICER` or `ADMIN` realm role to the test user in Keycloak. Sign out and back in to obtain a token with the new audience.

Restart Incident, Resource, Volunteer and the Gateway after the code changes. Rebuild and recreate Recovery from `Backend\recovery-service` with

```powershell
docker compose up -d --build recovery-service
docker compose ps
docker compose logs --tail 100 recovery-service
```

Keep Eureka, Keycloak, PostgreSQL and RabbitMQ available as required by your local setup. Avoid `docker compose down -v` because it deletes the database volume. Restart the frontend if it is not using live reload.

## Verify

1. Open the frontend, sign in as an OFFICER and list Recovery projects. Create a project linked to a verified incident with its matching forest zone.
2. Open its incident context and damage assessments to exercise the authenticated Recovery-to-Incident call.
3. Allocate equipment or register a volunteer against the project to exercise the respective service-to-service lookup.
4. Request `http://localhost:8084/projects` without a token. Expect 401. A valid REPORTER token should receive 403. A signed-in OFFICER should receive 200.
5. A Resource or Volunteer client token can read a specific project, but cannot list or modify projects. A token with the wrong audience is rejected with 401.

This setup is for local development. For deployment use HTTPS, a canonical public issuer, appropriately configured internal JWKS/token URLs and a secret manager. Incident integration protection covers the `/api/incidents` read API. Review the remaining services and legacy routes separately before exposing them publicly.
