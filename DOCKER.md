# Run ReVerde with Docker

One command starts the databases, Keycloak, RabbitMQ, Eureka, the Gateway and the 7 microservices.

## Start

1. Open Docker Desktop.
2. Stop the services running in IntelliJ, because they use the same ports.
3. From this folder:

```powershell
docker compose up -d --build
```

The first build downloads the libraries and takes a while. After a start, wait about two minutes for the Gateway to find
every service.

The website runs separately, from `Frontend`:

```powershell
npm start
```

| Page | Address |
|---|---|
| Website | http://localhost:4200 |
| Gateway and Swagger | http://localhost:18080/swagger-ui.html |
| Eureka | http://localhost:8761 |
| Keycloak | http://localhost:8180 |
| RabbitMQ | http://localhost:15672 |

## Charts (optional)

Prometheus and Grafana show live charts of incident-service on http://localhost:3000:

```powershell
docker compose --profile monitoring up -d --no-deps prometheus grafana
```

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
| Setup | `db-setup` creates the missing databases. `keycloak-setup` adds the service clients and saves their secrets in the ignored `.env` files. |
| Volumes | Databases, Keycloak accounts and incident photos are kept when the containers stop. |
| Variables | Addresses and passwords are given to each service in `docker-compose.yml`. The passwords are for local development only. |
