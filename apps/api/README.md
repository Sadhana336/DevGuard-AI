# API service

The DevGuard AI API foundation uses Java 21, Spring Boot 4.2.1, and Gradle with the Groovy DSL. The architecture boundaries are documented in [the repository architecture guide](../../docs/ARCHITECTURE.md).

## Included foundation

- Spring MVC, Actuator, Spring Data JPA, Bean Validation, and the PostgreSQL JDBC driver.
- `GET /api/health`, which returns `{"status":"UP"}`.
- Environment-based server and PostgreSQL connection settings in `src/main/resources/application.yml`.
- Actuator's database health contributor at `/actuator/health/db` and in the aggregate `/actuator/health` endpoint.
- MockMvc health route and database health tests.

Database credentials are required via `DATABASE_USERNAME` and `DATABASE_PASSWORD`; passwords have no source-controlled default. The development database name defaults to `devguard_ai`, and `DATABASE_HOST` and `DATABASE_PORT` default to `localhost` and `5432`.

No authentication or database entities are included yet.

## Build and test

From this directory in PowerShell:

```powershell
.\gradlew.bat test
```

Configure local database values in the process environment before running the API:

```powershell
$env:DATABASE_HOST = 'localhost'
$env:DATABASE_PORT = '5432'
$env:DATABASE_NAME = 'devguard_ai'
$env:DATABASE_USERNAME = '<local-database-role>'
$env:DATABASE_PASSWORD = '<local-development-password>'
.\gradlew.bat bootRun
```

The server listens on port `8080` by default. Set `SERVER_PORT` to override it. The application connects to PostgreSQL on startup; start PostgreSQL 17 and create the `devguard_ai` database before running it.
