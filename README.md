# DevGuard AI

DevGuard AI is a production-oriented developer security platform. This repository is the monorepo foundation for the project; Phase 1 establishes its structure, operating principles, and local setup. It does not contain application features yet.

## Repository layout

- `apps/web/` — browser client (planned: TypeScript and Node.js toolchain).
- `apps/api/` — primary HTTP API (planned: Java 21).
- `services/analyzer/` — isolated analysis service (planned: Python 3.12).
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

Phase 1 repository foundation only. Runtime projects, database migrations, and product functionality will be added in later phases.

## Development principles

- Keep components independently buildable and deployable where practical.
- Put cross-component interfaces in `packages/contracts/` and document breaking changes.
- Make security, privacy, and operational behavior explicit in design and review.
- Keep secrets out of source control, logs, and generated artifacts.

## License

License selection is pending. Do not assume this repository grants rights to redistribute or use its contents.
