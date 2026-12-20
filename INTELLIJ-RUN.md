# Start Reverde from IntelliJ

Open the repository root in IntelliJ IDEA and enable the Maven plugin. Set the Project SDK and Maven runner JDK to JDK 17 or newer. The shared configurations are stored in `.run/`.

1. Start Docker Desktop.
2. In the Run configuration selector choose **Reverde - Prepare** and click Run. Wait for its successful completion. It prepares PostgreSQL, Keycloak, RabbitMQ and missing frontend/Analytics dependencies. It does not start the applications.
3. Select **Reverde - Platform** and click Run. IntelliJ launches the Java services, Eureka, Gateway, Analytics and the web frontend in separate Run consoles. Open **View → Tool Windows → Services** to group the consoles if desired.
4. Open http://localhost:4200/ for the web app, http://localhost:18080/swagger-ui.html for Swagger and http://localhost:8761/ for Eureka. Registration can take a short time because compound launches run in parallel.
5. Stop the compound in IntelliJ. If prompted, stop its running configurations. Docker infrastructure remains available for later runs.

The configurations can also run individual applications. Run Prepare first when starting a fresh session. Do not run `run-all.bat` or a second standalone Recovery container at the same time. They use the same application ports. If the old launcher is running, stop it with `stop-all.bat` before starting the IntelliJ compound.

If IntelliJ does not show the configurations, reopen the project root and ensure Maven support is enabled. If prompted, trust the project and load Maven projects. `dev-tools/intellij/pom.xml` can be linked as a Maven project if required. For Java breakpoints, open the service's `*Application.java` and use its green Debug action after stopping that service's Maven configuration. Keep the other dependencies running.

Prepare uses the existing local database provisioning script and preserves database volumes. It will report a conflict if Windows PostgreSQL is listening on port 5432. Do not stop a Windows database service used by other applications without checking first. Local Keycloak client secrets are provisioned only when missing and remain in ignored `.env` files. The first Maven, npm and Python downloads can take several minutes.
