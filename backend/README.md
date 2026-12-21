# NAGRIK Backend (Java 25 + Spring Boot 4)

REST API and deterministic **Journey-Impact Gate (JIG)** engine with Spring `JdbcClient` persistence.

## Prerequisites
- Java 25 JDK
- MySQL 8

The repository includes the official Maven Wrapper, so a separate Maven installation is not required.

## Configure Local Environment
Copy `.env.example` to `.env`, then set the local MySQL connection values. Configure provider or admin keys only when those integrations are needed. Keep real credentials in the ignored `.env` file.

```powershell
Copy-Item .env.example .env
```

The development profile connects to MySQL 8. H2 is test-scoped and used only by automated tests. The dev migration runner applies the versioned SQL migrations in `src/main/resources/db/migration/`.

Run the backend tests without connecting to MySQL:

```powershell
.\mvnw.cmd -B test
```

## Run Locally (Dev Profile)
With MySQL available at the configured endpoint, start the backend from PowerShell:

```powershell
.\start-dev.ps1
```

Health check: `http://localhost:8080/api/v1/health`

## Production
The production profile requires a TLS-enabled MySQL connection and configured credentials. Automatic migrations and synthetic development packs are disabled in that profile; provision the schema before startup.

## Admin Endpoints
All `/api/v1/admin/**` routes require `ROLE_ADMIN` via the configured `NAGRIK_ADMIN_API_KEY`. The `X-Dev-Role: dev-admin` bypass is available only when development admin access is enabled in the dev profile.
