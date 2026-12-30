# Run ReVerde with Docker

One command starts the databases, Keycloak, RabbitMQ, Eureka, the Gateway, the 7 microservices and the website.

## Start

1. Open Docker Desktop.
2. Stop the services running in IntelliJ, because they use the same ports.
3. From this folder:

```powershell
docker compose --profile web up -d --build
```

The first build downloads the libraries and takes a while. After a start, wait about two minutes for the Gateway to find
every service.

To work on the website code, leave out `--profile web` and start the website from `Frontend` with Node.js (`npm ci`, then
`npm start`). Both use port 4200, so run one at a time.

| Page | Address |
|---|---|
| Website | http://localhost:4200 |
| Gateway and Swagger | http://localhost:18080/swagger-ui.html |
| Eureka | http://localhost:8761 |
| Keycloak | http://localhost:8180 |
| RabbitMQ | http://localhost:15672 |

The project always uses the same Docker names and ports. If another copy of it runs from another folder, stop that copy first.

## Charts (optional)

Prometheus and Grafana show live charts on http://localhost:3000. There are two dashboards: one for incident-service, one
for volunteer-service and resource-service (requests, errors, memory, volunteers, stock):

```powershell
docker compose --profile monitoring up -d --no-deps prometheus grafana
```

## Several copies of a service (optional)

incident-service, volunteer-service and resource-service can run several times. The Gateway shares the requests between
the copies, and stops using a copy that is stopped:

```powershell
docker compose up -d --no-deps --scale resource-service=2 resource-service
```

## Cloud and Kubernetes (optional)

See [documentation/deployment.md](documentation/deployment.md).

## Check and stop

```powershell
docker compose ps
```

```powershell
docker compose logs -f incident-service
```

```powershell
docker compose stop
```

Do not use `docker compose down -v`: it deletes the databases and the Keycloak accounts.

## How it works

| Topic | Choice |
|---|---|
| Network | The containers share one network and call each other by name. The microservices have no port on the PC, so they are reached through the Gateway. |
| Start-up order | `depends_on` with health checks: databases, Keycloak, RabbitMQ and Eureka first, then the microservices. |
| Setup | `db-setup` creates the missing databases and sets the passwords of their accounts, so old data still works with a new copy of the project. `forest-db-setup` prepares old forest zones for the latest migration. `keycloak-setup` adds the service clients and saves their secrets in the ignored `.env` files. |
| Volumes | Databases, Keycloak accounts and incident photos are kept when the containers stop. |
| Variables | Addresses and passwords are given to each service in `docker-compose.yml`. The passwords are for local development only. |
