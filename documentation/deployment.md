# Deploy ReVerde: one PC, the cloud, Kubernetes

The same images are used everywhere.

| Where | Command | Guide |
|---|---|---|
| Any PC with Docker | `docker compose --profile web up -d --build` | [DOCKER.md](../DOCKER.md) |
| One server on the Internet, with HTTPS | Compose with `docker-compose.cloud.yml` | Part 1 |
| Kubernetes | `kubectl apply -k Backend` | Part 2 |

## Part 1. Cloud: one server with HTTPS

You need a Linux server (x86, about 8 GB of memory, 40 GB of disk) with Docker, at any provider, with the ports **80, 443
and 8180** open. HTTPS is required: the Keycloak sign-in does not work on a plain `http://` address other than localhost.

1. **Domain.** Point a domain to the server. Without a domain, use `<ip>.sslip.io`: for the address 203.0.113.7, the
   domain is `203.0.113.7.sslip.io`.
2. **Settings.** On the server, clone the project and create a file `.env` next to `docker-compose.yml`. Git ignores it.

   ```
   REVERDE_DOMAIN=203.0.113.7.sslip.io
   KEYCLOAK_ADMIN_PASSWORD=<a long password of your own>
   ```

3. **Start.**

   ```bash
   docker compose -f docker-compose.yml -f docker-compose.cloud.yml --profile web up -d --build
   ```

4. **Change the password of `admin@reverde.tn` at once.** Its first password is written in this repository, so anyone can
   read it. Open `https://<domain>:8180/admin/`, sign in with `admin` and the password of step 2, choose the realm `reverde`, then
   *Users*, the account, *Credentials*, *Reset password*.
5. Open `https://<domain>`.

How it works: the `web` container (Caddy) gets the HTTPS certificate by itself, serves the website, and sends the API calls to the
Gateway. Databases, RabbitMQ, Eureka and the Gateway have no public port.

Limits: this is a demonstration server. Keycloak runs in development mode, and the database passwords are those of
`docker-compose.yml`, reachable only from inside the server.

## Part 2. Kubernetes

The files are `Backend/kustomization.yaml` and `Backend/kubernetes/`:

| File | Content |
|---|---|
| `namespace.yaml` | The namespace `reverde` |
| `config.yaml` | Addresses (ConfigMap) and passwords (Secret) |
| `infrastructure.yaml` | PostgreSQL, PostGIS, Keycloak and RabbitMQ, with their volumes |
| `keycloak-setup.yaml`, `save-clients.cjs` | A job that creates the Keycloak clients once and saves their secrets |
| `services.yaml` | Eureka, the Gateway, the 7 microservices and the website |

### On the PC, with Docker Desktop

1. In Docker Desktop, open *Settings*, *Kubernetes*, and enable it with the type *Kubeadm*, which uses the images built on the PC.
2. Build the images, and stop Compose, because both use the same ports:

   ```powershell
   docker compose --profile web build
   ```

   ```powershell
   docker compose --profile web stop
   ```

3. Start everything, then wait until each pod is ready (a few minutes):

   ```powershell
   kubectl apply -k Backend
   ```

   ```powershell
   kubectl get pods -n reverde
   ```

4. Open http://localhost:4200. The databases are new: they are not those of Compose.

### What to show

- **Load balancing.** volunteer-service and resource-service have 2 copies. The Gateway shares the requests between them through
  Eureka.

  ```powershell
  kubectl scale deployment resource-service -n reverde --replicas=3
  ```

- **Fault tolerance.** Delete one pod: Kubernetes starts a new one, and the other copy answers meanwhile.

  ```powershell
  kubectl delete -n reverde (kubectl get pods -n reverde -l app=resource-service -o name | Select-Object -First 1)
  ```

- **Start-up order.** Each pod waits for its database, Keycloak and RabbitMQ in an init container.

Stop it with `kubectl delete -k Backend`. This also deletes the data of the cluster, not the data of Compose.

### On a cluster in the cloud

Push the images to a registry and write their names in `images:` of `Backend/kustomization.yaml`. Replace the passwords of
`config.yaml`. Set the public Keycloak address in `SECURITY_ISSUER_URI` and `REVERDE_SECURITY_ISSUER` (`config.yaml`) and `KC_HOSTNAME` (`infrastructure.yaml`), and put
HTTPS in front of the website and Keycloak.
