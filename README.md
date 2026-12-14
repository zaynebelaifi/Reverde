# Reverde

A microservices platform for forest fire prevention, monitoring, and post-fire recovery in Tunisia.

- [Architecture, routes, setup, and acceptance guide](documentation/gateway-and-clients.md)
- [Backend](Backend/README.md): Eureka, load-balanced gateway, six Spring Boot business services with separate PostgreSQL databases, and FastAPI analytics
- [Angular web and Ionic mobile](Frontend/README.md): shared gateway client; six web workspaces and four mobile workspaces
- [Architecture presentation](documentation/presentation/indexDoc.html): domain boundaries and target workflows
- [Postman collection](documentation/postman/Reverde-Gateway.postman_collection.json)

Unified Swagger: http://localhost:18080/swagger-ui.html after starting the backend with the default ports.
Forest, fire risk, incidents, recovery, volunteers, and resources expose domain APIs and persistence. Analytics currently exposes connectivity and health endpoints. Authentication and asynchronous workflows remain planned.
