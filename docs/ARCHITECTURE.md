# Architecture

## Purpose and scope

This document records the initial architecture boundaries for DevGuard AI. It is a starting point for implementation, not a claim that runtime services already exist. Phase 1 creates no application behavior.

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
- **API (`apps/api`)**: identity and access enforcement, request validation, orchestration, persistence coordination, and stable external interfaces. Planned runtime: Java 21.
- **Analyzer (`services/analyzer`)**: isolated, resource-bounded analysis tasks. Planned runtime: Python 3.12. It should receive only the minimum data required and must not receive ambient credentials.
- **Contracts (`packages/contracts`)**: schemas for API requests/responses and asynchronous messages. Prefer explicit versions and compatibility rules over imports between application implementations.
- **PostgreSQL (`infra/postgres`)**: durable application state. Planned local baseline: PostgreSQL 17.

Node.js 26 and npm 11 are the planned web tooling baseline. Exact framework and build tool choices are deferred until the corresponding phase.

## Runtime interaction model

The intended request path is web client → API → persistence and, when required, a queued or otherwise isolated analyzer task. The API owns authorization and durable state transitions. Analyzer results return through a defined contract and are checked before persistence or display. Do not expose the database directly to the browser or analyzer.

The initial deployment topology, queue technology, identity provider, and cloud provider remain open decisions. Select them with explicit operational, security, and cost requirements before implementation.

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
