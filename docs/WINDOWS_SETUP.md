# Windows development setup

This guide covers the current local development setup. The verified machine baseline is Java 21, Python 3.12, Node.js 26, npm 11, Git, and PostgreSQL 17.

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

For local settings, copy the root template (and the API template when configuring API-only values):

```powershell
Copy-Item .env.example .env
Copy-Item apps/api/.env.example apps/api/.env
```

Replace placeholders only with local development values. Do not use production credentials or commit `.env`. Set a shared random ANALYTICS_SERVICE_KEY of at least 32 bytes in both the API and analyzer process environments.

## 4. PostgreSQL

PostgreSQL 17 is the local database baseline. Create a local `devguard_ai` database and configure DATABASE_HOST, DATABASE_PORT, DATABASE_NAME, DATABASE_USERNAME, and DATABASE_PASSWORD for the API. Do not point development work at production data.

## 5. Run the API and analytics service

Start PostgreSQL, then start the analyzer in one PowerShell window:

```powershell
Set-Location .\services\analyzer
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -e '.[test]'
$env:ANALYTICS_SERVICE_KEY = '<same-random-value-configured-for-the-API>'
python -m uvicorn analyzer.main:app --host 127.0.0.1 --port 8001
```

In another PowerShell window, configure the API variables from its ignored local environment file, then:

```powershell
Set-Location .\apps\api
Get-Content .env | Where-Object { $_ -match '^[A-Za-z_][A-Za-z0-9_]*=' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    Set-Item -Path "Env:$name" -Value $value
}
.\gradlew.bat test
.\gradlew.bat bootRun
```

The Java API listens on port 8080; the analyzer binds to loopback port 8001. Run the analyzer test suite with `python -m pytest` from `services/analyzer`. See each component README for full configuration details.

## 6. Windows notes

- Run commands from PowerShell unless a component guide says otherwise.
- Keep the checkout in a user-writable path and avoid machine-specific absolute paths in committed files.
- Use Git with consistent line endings; `.gitattributes` will be added alongside the first source projects if needed.
- Python virtual environments should be created inside the relevant component and remain untracked.
- Do not disable antivirus or execution policy protections to make a project script run; inspect scripts and use an appropriately scoped policy if required.

## Troubleshooting

If a command is not found or reports an unexpected version, inspect `Get-Command <tool>` and the machine `PATH`, then reopen PowerShell after updating the installation. For repository-specific issues, include the command and sanitized output in a report; remove tokens, local usernames, and private paths first.
