# Architecture

## Purpose and scope

This document records the current architecture boundaries for DevGuard AI.

## Monorepo boundaries

```text
apps/
  web/                  Browser-facing client
  api/                  Primary application API
services/
  analyzer/             Isolated analysis workloads
packages/
  contracts/            Shared, language-neutral interface definitions
infra/
  postgres/             Database assets and local infrastructure configuration
docs/                   Architecture and operational guidance
scripts/                Repository maintenance and developer commands
```

### Planned responsibilities

- **Web (`apps/web`)**: user interface and client-side input validation. It is not a trust boundary; authorization and validation must be enforced server-side.
- **API (`apps/api`)**: identity and access enforcement, request validation, orchestration, PostgreSQL persistence, monitoring execution, and stable external interfaces. Runtime: Java 21 and Spring Boot.
- **Analyzer (`services/analyzer`)**: isolated deterministic analytics tasks. Runtime: Python 3.12 and FastAPI. It receives minimized persisted check metrics and has no database credentials.
- **Contracts (`packages/contracts`)**: schemas for API requests/responses and asynchronous messages. Prefer explicit versions and compatibility rules over imports between application implementations.
- **PostgreSQL (`infra/postgres`)**: durable application state. Planned local baseline: PostgreSQL 17.

Node.js 26 and npm 11 are the planned web tooling baseline. Exact framework and build tool choices are deferred until the corresponding phase.

## Runtime interaction model

The request path is web client → API → PostgreSQL and, for analytics, API → internal analyzer. The API owns authorization and reads persisted monitoring observations before making a bounded internal call. The analyzer returns deterministic aggregates and anomaly signals through the versioned [analytics contract](../packages/contracts/analytics/v1/README.md). The analyzer is stateless and does not access PostgreSQL. Do not expose the database directly to the browser or analyzer.

The deployment topology, queue technology, identity provider, and cloud provider remain open decisions. The current analyzer integration uses a shared internal key; production remote deployments also require private networking, TLS, key rotation, and service availability controls.

## Data and trust boundaries

- Treat all user-supplied source, repository metadata, uploaded artifacts, and analyzer output as untrusted.
- Keep tenant/user ownership checks in the API and apply them to every data access path.
- Separate the public web/API boundary from internal worker and database networks.
- Use explicit retention and deletion rules for submitted code and derived results before accepting real user data.
- Avoid storing source content when a derived finding or reference is sufficient.

## Quality attributes

- **Security:** least privilege, secure defaults, dependency review, auditable access, and threat modeling for new data flows.
- **Reliability:** bounded workloads, timeouts, retries only where safe, idempotent task handling, and observable failures.
- **Maintainability:** clear ownership boundaries, documented contracts, reproducible local setup, and automated checks added with implementation.
- **Portability:** keep local development usable on Windows and avoid hard-coding machine-specific paths or credentials.

## Decision record

Initial choices are the monorepo layout and the language/runtime baselines already verified for this environment. Frameworks, deployment, authentication, queueing, and data retention are intentionally not fixed by this foundation phase.
