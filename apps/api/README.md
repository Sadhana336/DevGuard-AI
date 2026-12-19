# API service

The DevGuard AI API uses Java 21, Spring Boot 4.2.1, and Gradle with the Groovy DSL. Architecture boundaries are documented in [the repository architecture guide](../../docs/ARCHITECTURE.md).

## Local configuration

PostgreSQL connection values are supplied through environment variables: `DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD`. The host, port, and database defaults are `localhost`, `5432`, and `devguard_ai`; username and password have no source-controlled default. Flyway applies schema migrations from `src/main/resources/db/migration` at startup. Hibernate validates the migrated schema and does not create tables.

Session cookies are HttpOnly, SameSite=Lax, and Secure by default. For local HTTP development only, set `SESSION_COOKIE_SECURE=false`; use HTTPS and Secure cookies outside local development. `WEB_ORIGIN` is the single allowed credentialed frontend origin and defaults to `http://localhost:5173`.

## Authentication API

All request bodies and responses use JSON. Registration and login require the CSRF token described below.

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/api/auth/csrf` | Obtain a CSRF token and `XSRF-TOKEN` cookie. |
| `POST` | `/api/auth/register` | Create an account from `name`, `email`, and `password`. |
| `POST` | `/api/auth/login` | Authenticate and create an HTTP session. |
| `GET` | `/api/auth/me` | Return the current user's public profile. |
| `POST` | `/api/auth/logout` | Invalidate the session and clear the CSRF cookie. |

For React, make credentialed requests with `credentials: 'include'`. Read the `XSRF-TOKEN` cookie and send its value in the `X-XSRF-TOKEN` header for `POST`, `PUT`, and `DELETE` requests. Fetch `/api/auth/csrf` again after login and logout. The session cookie is HttpOnly; the CSRF cookie is intentionally readable by the frontend and is not an authentication credential.

Passwords are hashed with BCrypt (work factor 12). Passwords must be 12–72 characters and at most 72 UTF-8 bytes. Email addresses are trimmed and normalized to lowercase; the database unique constraint prevents duplicates. Responses never include password hashes. Invalid login responses do not distinguish unknown email from incorrect password.

## Project API

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/projects` | Create a project; creator becomes owner and member. |
| `GET` | `/api/projects` | List projects where the caller is a member. |
| `GET` | `/api/projects/{projectId}` | Read a project as a member. |
| `PUT` | `/api/projects/{projectId}` | Update project details as an editor or owner. |
| `DELETE` | `/api/projects/{projectId}` | Delete a project as its owner. |
| `GET` | `/api/projects/{projectId}/members` | List members as a project member. |
| `POST` | `/api/projects/{projectId}/members` | Add an existing user as an editor or viewer; owner only. |
| `DELETE` | `/api/projects/{projectId}/members/{userId}` | Remove a non-owner member; owner only. |

Owners can read, update, delete, and manage membership. Editors can read and update. Viewers can read. Non-members receive `404` for project reads to avoid disclosing private project existence; members without a required role receive `403`.

Validation and application errors use a consistent JSON response containing `timestamp`, `status`, `error`, `message`, `path`, and `fieldErrors`. Filter-level authentication and CSRF failures use the same shape.

## Health and persistence

- `GET /api/health` returns `{"status":"UP"}`.
- `/actuator/health` and `/actuator/health/db` report application and PostgreSQL health.
- Flyway migration `V1` creates users, projects, and project membership tables. No authentication bypass or user deletion endpoint is provided.

## Build and test

From this directory in PowerShell, with the PostgreSQL environment variables set:

```powershell
.\gradlew.bat test
```

Run the API with PostgreSQL available:

```powershell
$env:DATABASE_HOST = 'localhost'
$env:DATABASE_PORT = '5432'
$env:DATABASE_NAME = 'devguard_ai'
$env:DATABASE_USERNAME = '<local-database-role>'
$env:DATABASE_PASSWORD = '<local-development-password>'
.\gradlew.bat bootRun
```

The server listens on port `8080` by default. Set `SERVER_PORT` to override it.
