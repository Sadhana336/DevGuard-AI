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

## API monitoring

Monitor routes are nested under `/api/projects/{projectId}/monitors`. Project members may view monitors and history; owners and editors may create, update, delete, and run checks. `POST /api/projects/{projectId}/monitors` creates a monitor; `GET` on the collection and `GET /{monitorId}` list and read; `PUT` replaces configuration, `PATCH` updates supplied fields, and `DELETE /{monitorId}` deletes it. `POST /{monitorId}/checks` runs a check immediately. `GET /{monitorId}/checks` returns up to 100 recent results and `GET /{monitorId}/stats` returns uptime, average latency, and p95 latency for those results.

Monitors can issue GET, POST, PUT, PATCH, and DELETE requests, with JSON bodies, query parameters, headers, and NONE/BASIC/BEARER authentication. Request configuration is encrypted at rest using AES-256-GCM. Set `MONITOR_CONFIG_ENCRYPTION_KEY` to a base64-encoded 32-byte key; generate one locally with `[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`. An ignored-file template is provided as `.env.example`. Keep the actual key in a secret manager or ignored local environment file and back it up securely; rotating it requires re-encrypting monitor configurations before deploying the new key.

The scheduler checks enabled monitors on their configured interval (minimum 30 seconds, maximum 24 hours). Per-request timeout is limited to 1–30 seconds. Results include timestamp, status, success, duration, and sanitized error details. HTTPS checks read the presented leaf certificate expiry independently; the actual API request still uses normal TLS certificate and hostname verification, and determines request success.

Outbound checks allow only HTTP(S) hosts resolving exclusively to globally routable addresses. DNS resolution is checked before persistence and again by the connection manager when connecting; redirects are rejected. The client has bounded connect/response timeouts, does not use environment proxies, and caps response reads at 1 MiB. Local, private, link-local, reserved, multicast, transition and metadata destinations are rejected. Sensitive request configuration is not returned in monitor APIs or logged; error details intentionally avoid response bodies and exception messages.

Flyway migration `V2` adds `api_monitors` and `monitor_checks` with project foreign keys, method/range constraints, and result-history indexes.

## Analytics (Phase 5)

`GET /api/projects/{projectId}/monitors/{monitorId}/analytics?from=<ISO-8601>&to=<ISO-8601>` returns analytics for the requested half-open time range. Both query parameters are optional; omitted values mean the previous 24 hours ending now. Ranges must be positive and no longer than 90 days. Project membership is checked before history is read; members may view analytics. More than 50,000 observations are rejected with a request error so callers can narrow the range.

The response includes total/successful observations, availability and failure rate, latency sample count, average/minimum/maximum and P50/P95/P99 latency, status-code distribution, populated time buckets, historical anomalies, and deterministic incident explanations. Availability uses all observed checks; latency uses successful checks. Percentiles use linear interpolation. Empty history returns `dataStatus: insufficient_history` with nullable rates and latency statistics. No observations or empty time buckets are synthesized.

The API queries persisted PostgreSQL rows and calls the stateless analyzer at `ANALYTICS_SERVICE_URL` (default `http://127.0.0.1:8001`) with `ANALYTICS_SERVICE_KEY`. Configure the same randomly generated 32-byte-or-longer key in both processes. The API permits plain HTTP only for loopback targets and requires HTTPS for remote analyzer URLs. The analyzer has no database access and receives no target URL, headers, credentials, query parameters, request bodies, or project/user metadata. See the [analyzer run guide](../../services/analyzer/README.md) and [internal contract v1](../../packages/contracts/analytics/v1/README.md).

The analyzer flags runs of three or more consecutive failed checks and latency values above a robust threshold based on the preceding ten successful samples (median and median absolute deviation, with minimum relative/absolute thresholds). Fewer than ten preceding latency samples do not produce latency anomalies. Explanations are deterministic templates, not generated text. Signals are advisory and do not establish root cause.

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
