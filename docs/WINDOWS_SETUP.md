# Windows development setup

This guide covers the Phase 1 repository foundation. The verified machine baseline is Java 21, Python 3.12, Node.js 26, npm 11, Git, and PostgreSQL 17. Later phases may add component-specific tools.

## 1. Confirm tools

Open PowerShell and check the installed commands:

```powershell
java -version
python --version
node --version
npm --version
git --version
psql --version
```

Expected major versions: Java 21, Python 3.12, Node 26, npm 11, and PostgreSQL 17. If Windows has multiple installations, confirm the selected executable with `Get-Command java, python, node, npm, git, psql`.

## 2. Get the repository

If you already have this folder, open PowerShell there. Otherwise clone the repository using its configured remote, then enter the checkout:

```powershell
git clone <repository-url> DevGuard-AI
Set-Location .\DevGuard-AI
```

## 3. Local configuration

When a component needs local settings, copy the template:

```powershell
Copy-Item .env.example .env
```

Replace placeholders only with local development values. Do not use production credentials or commit `.env`. Phase 1 does not require environment variables to run an application.

## 4. PostgreSQL

PostgreSQL 17 is the planned local database baseline. Database creation, schema migrations, and application connection settings will be documented with the phase that introduces them. Do not point development work at production data.

## 5. Windows notes

- Run commands from PowerShell unless a component guide says otherwise.
- Keep the checkout in a user-writable path and avoid machine-specific absolute paths in committed files.
- Use Git with consistent line endings; `.gitattributes` will be added alongside the first source projects if needed.
- Python virtual environments should be created inside the relevant component and remain untracked.
- Do not disable antivirus or execution policy protections to make a project script run; inspect scripts and use an appropriately scoped policy if required.

## Troubleshooting

If a command is not found or reports an unexpected version, inspect `Get-Command <tool>` and the machine `PATH`, then reopen PowerShell after updating the installation. For repository-specific issues, include the command and sanitized output in a report; remove tokens, local usernames, and private paths first.
