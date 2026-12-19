# DevGuard Analytics Service

Internal Python 3.12/FastAPI service for deterministic aggregation of persisted API monitor checks. The service is stateless and has no database credentials. It accepts only monitor UUID, requested time range, timestamp, HTTP status, success flag, and response time. It must never receive monitor URLs, request headers, credentials, query values, or bodies.

## Run locally (PowerShell)

```powershell
cd services/analyzer
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -e '.[test]'
$env:ANALYTICS_SERVICE_KEY = '<same-random-local-value-as-apps/api>'
python -m uvicorn analyzer.main:app --host 127.0.0.1 --port 8001
```

Use at least 32 random bytes for the internal key; store it only in ignored local environment configuration or a secret manager. Bind to loopback for single-machine development. A remote deployment must use a private network plus TLS and secret rotation.

Run tests with `python -m pytest`. The internal endpoint requires `X-DevGuard-Internal-Key`; `/health` reports process readiness only and does not expose configuration. No paid AI API is used.

See [the versioned analytics contract](../../packages/contracts/analytics/v1/README.md), [API setup and routes](../../apps/api/README.md), and [security boundaries](../../docs/SECURITY.md).
