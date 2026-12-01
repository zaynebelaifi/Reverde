# Analytics Service

FastAPI demonstration service for technological diversity.

- Port: 8090
- Run: .venv\\Scripts\\python.exe -m uvicorn main:app --port 8090 --reload
- Swagger UI: http://localhost:8090/docs
- OpenAPI: http://localhost:8090/openapi.json

When starting the Java services in IntelliJ, start this Python service separately.
From the repository root in PowerShell:

```powershell
./Backend/analytics-service/start.ps1
```

Keep that terminal running. The script avoids duplicate instances, advertises its
loopback address to Eureka, and waits for Ctrl+C to stop. Start Eureka first.
The gateway uses discovery, so allow its registry to refresh after startup.
Test through the gateway at http://localhost:18080/analytics/hello or select
Analytics at http://localhost:18080/swagger-ui.html. A 503 means no reachable
Analytics instance has been discovered; running the Angular client alone does
not start the Python backend.
