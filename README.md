# NAGRIK — Decision-Safe Voice Journey Engine

> **"Don't just understand the citizen. Verify the consequences before acting."**

Built by **TEAM TEKMAAN** (**Syed Amaan**, **Md Khaja Fakruddin**, **Abul Ala Hamza**) for **EY Techathon 7.0 — Challenge I: AI for Every Citizen**.

NAGRIK is a voice-first citizen-service preparation engine that converts a citizen's spoken requirement into a verified, source-grounded, and structured service-readiness journey.

Its core innovation is the deterministic **Journey-Impact Gate (JIG)** implemented in Java:
1. **Critical Fact Mapping** — identifies critical facts required by an approved service journey with explicit types, constraints, workflow dependencies, and source references.
2. **Counterfactual Outcome Evaluation** — evaluates supported interpretations of uncertain facts against the same immutable journey specification and compares material output signatures (pathway, required information, document checklist, mock application fields, next permitted action).
3. **Outcome-Aware Clarification** — asks the minimum clarification required to distinguish materially different outcomes, and never silently converts uncertain facts into confirmed facts.
4. **Selective Workflow Containment** — holds only workflow steps dependent on unresolved critical facts while letting independent steps continue safely.

## Repository Structure

```text
NAGRIK/
├── frontend/     # Next.js App Router, React, TypeScript, Tailwind CSS
├── backend/      # Java 25, Spring Boot 4, MySQL-backed REST API + deterministic JIG engine
├── docs/         # API contracts, architecture & safety notes
└── start-nagrik.ps1 # Local launcher for MySQL, backend, and frontend
```

## Architecture

- **Frontend:** Next.js 15 App Router, React, TypeScript, and Tailwind CSS.
- **Backend:** Java 25 and Spring Boot 4 REST API using Spring `JdbcClient` with MySQL 8.
- **Decision safety:** the deterministic Journey-Impact Gate (JIG) evaluates service outcomes without delegating its decisions to an LLM.
- **AI integrations:** Gemini supports bounded candidate fact extraction; Sarvam provides speech-to-text and text-to-speech when configured.
- **Service-pack data:** the versioned Telangana ePASS Post-Matric Fresh 2026-27 pack and its source manifest are under `backend/src/main/resources/datasets/telangana/epass/pms-fresh-2026-27/`.

## Quick Start

### 1. Environment Variables
```bash
cp backend/.env.example backend/.env
```
Set the local MySQL connection values and, when needed, `GEMINI_API_KEY`, `SARVAM_API_KEY`, and `NAGRIK_ADMIN_API_KEY` in `backend/.env`. Keep real credentials out of tracked files. H2 is used only for automated tests; the application runs against MySQL 8.

### 2. Start the Application
On Windows, start the configured local MySQL instance, backend, and frontend with:
```powershell
.\start-nagrik.ps1
```
If MySQL is already running, the backend can be started separately with `.\backend\start-dev.ps1`. It listens on `http://localhost:8080`; health check: `GET /api/v1/health`.

### 3. Frontend (Next.js App Router)
See [frontend/README.md](frontend/README.md). The launcher starts it at `http://localhost:3000`.

### 4. MySQL Database
The backend uses MySQL 8. Development migrations are versioned under `backend/src/main/resources/db/migration/` and applied on startup. The production profile disables automatic migrations, so provision the schema before deploying.

## Build and Test

The backend includes the official Maven Wrapper:

```powershell
.\backend\mvnw.cmd -B test
```

Build and type-check the frontend:

```powershell
cd frontend
npm ci
npm run build
npx tsc --noEmit
```

GitHub Actions runs the backend tests and frontend build/type-check without production credentials. Backend tests use the isolated H2 test profile; no MySQL or AI provider secrets are needed in CI.

## Vercel Services

The root `vercel.json` defines separate frontend and backend container services. Requests under `/api/` are routed to Spring Boot; other paths are routed to Next.js. The production frontend uses the same-origin `/api/v1` path. Both containers use the Vercel `PORT` environment variable; configure `PORT=3000` for the Vercel project.

Production requires a separately provisioned, TLS-enabled MySQL 8 database and backend-only environment variables in Vercel. Do not use local database credentials or expose backend secrets through `NEXT_PUBLIC_*` variables. The Vercel configuration does not provision a database or deploy the project.

### Safety Notice
Service-pack source snapshots and manifests are stored under `backend/src/main/resources/datasets/`. The development demo dataset is explicitly synthetic. NAGRIK never makes official eligibility decisions, submits government applications, or invents undocumented requirements.

### Manual Frontend Start
```bash
cd frontend
npm install
npm run dev
```
