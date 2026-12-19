# Security

## Security posture

DevGuard AI is intended to handle security-related developer data, which may include proprietary source code and vulnerability details. Treat that data as confidential and potentially sensitive. This repository currently contains foundation documentation only; no security controls are implemented by these documents.

## Baseline requirements for implementation

- **Secrets:** load credentials from environment-specific secret stores; keep local secrets in ignored `.env` files. Never commit credentials, private keys, tokens, or production data.
- **Identity and authorization:** deny by default, use least privilege, validate ownership at the API boundary, and protect administrative actions with explicit authorization.
- **Input handling:** validate type, size, and format at every service boundary. Treat source code, archives, URLs, filenames, and analyzer output as untrusted. Prevent path traversal, archive expansion abuse, injection, and unsafe URL fetching.
- **Analyzer isolation:** run untrusted analysis in a constrained environment with no unnecessary network access, minimal filesystem access, resource/time limits, and no ambient host or cloud credentials.
- **Data protection:** use encrypted transport and appropriately protected storage. Define access, retention, deletion, and backup policies before collecting real user data.
- **Logging:** record security-relevant events without logging secrets, full source files, tokens, or unnecessary personal data. Restrict and retain logs deliberately.
- **Dependencies and builds:** pin or constrain dependencies, review provenance and advisories, and keep build/release artifacts traceable to source revisions.
- **Errors and operations:** return generic external errors; keep diagnostic detail in access-controlled logs. Establish monitoring and incident response before production use.

## Reporting a vulnerability

Do not include a suspected vulnerability or sensitive exploit details in a public issue. No private vulnerability reporting channel has been configured yet. Before accepting external contributions or production data, publish a private reporting contact. Until then, do not send sensitive vulnerability details through a public issue tracker.

## Security review checklist for changes

1. Identify changed trust boundaries and sensitive data flows.
2. Check authentication, authorization, and tenant ownership paths.
3. Check input limits, parsing behavior, and error handling.
4. Check secret exposure in source, logs, tests, and build output.
5. Check dependency changes and required runtime permissions.
6. Update this document when controls, data categories, or reporting channels change.
