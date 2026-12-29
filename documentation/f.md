# ReVerde launch plan after Docker recovery

## Current blocker

Docker Desktop cannot attach its WSL virtual disk because the Windows system drive is almost full. The Docker data disk was backed up to:

`C:\Users\User\Desktop\docker_data-backup.vhdx`

Before continuing, free at least 10–20 GB on the C: drive, then restart Windows.

## Steps after restarting the PC

1. Confirm that the C: drive has enough free space.
2. Start Docker Desktop and wait until the Linux engine is ready.
3. Verify Docker with:

   ```powershell
   docker version
   docker ps
   ```

4. From the repository root, launch the platform:

   ```powershell
   .\run-all.bat
   ```

5. Confirm that these infrastructure services are healthy:

   - PostgreSQL on `localhost:5432`
   - Forest PostgreSQL on `localhost:5433`
   - RabbitMQ on `localhost:5672`
   - Keycloak on `localhost:8180`

6. Confirm that all ReVerde application services are listening:

   - Eureka: `8761`
   - Forest biodiversity: `8081`
   - Fire risk: `8082`
   - Incident: `8083`
   - Recovery: `8084`
   - Volunteer: `8085`
   - Resource: `8086`
   - Analytics: `8090`
   - API gateway: `18080`

7. Start the Angular frontend on `http://localhost:4200` if `run-all.bat` does not start it automatically.
8. Run the repository black-box verification script and inspect the service logs for startup or database errors.
9. Test the forest biodiversity API through the gateway, including health, zones, species, observations, and protected-area routes.
10. Record the black-box results and any defects under `documentation/`.

## Important

Do not reset Docker data before trying the storage cleanup and restart. If Docker still cannot start after the C: drive has sufficient free space, preserve the VHDX backup and then use Docker Desktop's repair or disk reset option.
