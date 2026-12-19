<<<<<<< HEAD
# DevGuard AI

DevGuard AI is a production-oriented developer security platform. The monorepo currently contains a Java/Spring Boot API with identity, project management and API monitoring, plus a Python/FastAPI service for deterministic historical analytics.

## Repository layout

- `apps/web/` — browser client (planned: TypeScript and Node.js toolchain).
- `apps/api/` — primary HTTP API (Java 21 and Spring Boot).
- `services/analyzer/` — isolated analytics service (Python 3.12 and FastAPI).
- `packages/contracts/` — versioned API and event contracts shared across components.
- `infra/postgres/` — PostgreSQL schema and local infrastructure assets.
- `scripts/` — cross-project developer and maintenance scripts.
- `docs/` — architecture, security, and environment documentation.

See [Architecture](docs/ARCHITECTURE.md), [Security](docs/SECURITY.md), and [Windows setup](docs/WINDOWS_SETUP.md).

## Prerequisites

The development environment has been verified with Java 21, Python 3.12, Node.js 26, npm 11, Git, and PostgreSQL 17. Setup instructions are in [docs/WINDOWS_SETUP.md](docs/WINDOWS_SETUP.md).

## Configuration

Copy `.env.example` to `.env` when local configuration is needed. Never commit `.env` or real credentials. The example file contains development defaults and placeholders, with no real credentials.

## Current status

Implemented: repository foundation, Spring API identity/project management/monitoring, and internal analytics service. React dashboard and advanced analytics remain future work.

## Development principles

- Keep components independently buildable and deployable where practical.
- Put cross-component interfaces in `packages/contracts/` and document breaking changes.
- Make security, privacy, and operational behavior explicit in design and review.
- Keep secrets out of source control, logs, and generated artifacts.

## License

License selection is pending. Do not assume this repository grants rights to redistribute or use its contents.
=======
# DevGuard-AI
AI-powered API monitoring and analytics platform
>>>>>>> origin/main
