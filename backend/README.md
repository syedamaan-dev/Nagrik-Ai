# NAGRIK Backend (Java 25 + Spring Boot 4)

REST API and deterministic **Journey-Impact Gate (JIG)** engine with Spring `JdbcClient` persistence.

## Prerequisites
- Java 25 JDK
- PostgreSQL 16+

The repository includes the official Maven Wrapper, so a separate Maven installation is not required.

## Configure Local Environment
Copy `.env.example` to `.env`, then set the PostgreSQL connection values. Configure provider or admin keys only when those integrations are needed. Keep real credentials in the ignored `.env` file.

```powershell
Copy-Item .env.example .env
```

The development and production profiles use PostgreSQL over TLS (`DB_SSL_MODE=require` by default). H2 is test-scoped and used only for supplementary automated tests. The migration runner applies versioned, checksummed SQL migrations transactionally and uses a PostgreSQL advisory lock to serialize startup migrations.

Run the backend tests without connecting to PostgreSQL:

```powershell
.\mvnw.cmd -B test
```

## Run Locally (Dev Profile)
With PostgreSQL available at the configured endpoint, start the backend from PowerShell:

```powershell
.\start-dev.ps1
```

Health check: `http://localhost:8080/api/v1/health`

## Production
The production profile requires a TLS-enabled PostgreSQL connection and configured credentials. Migrations are transactional and checksum-verified; synthetic development packs remain disabled in production. Use the Supabase Session Pooler endpoint when the backend host is limited to IPv4, keeping port `5432` and `DB_SSL_MODE=require`.

## Admin Endpoints
All `/api/v1/admin/**` routes require `ROLE_ADMIN` via the configured `NAGRIK_ADMIN_API_KEY`. The `X-Dev-Role: dev-admin` bypass is available only when development admin access is enabled in the dev profile.
