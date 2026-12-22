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
├── backend/      # Java 25, Spring Boot 4, PostgreSQL-backed REST API + deterministic JIG engine
├── docs/         # API contracts, architecture & safety notes
└── start-nagrik.ps1 # Local launcher for backend and frontend
```

## Architecture

- **Frontend:** Next.js 15 App Router, React, TypeScript, and Tailwind CSS.
- **Backend:** Java 25 and Spring Boot 4 REST API using Spring `JdbcClient` with PostgreSQL.
- **Decision safety:** the deterministic Journey-Impact Gate (JIG) evaluates service outcomes without delegating its decisions to an LLM.
- **AI integrations:** Gemini supports bounded candidate fact extraction; Sarvam provides speech-to-text and text-to-speech when configured.
- **Service-pack data:** the versioned Telangana ePASS Post-Matric Fresh 2026-27 pack and its source manifest are under `backend/src/main/resources/datasets/telangana/epass/pms-fresh-2026-27/`.

## Quick Start

### 1. Environment Variables
```bash
cp backend/.env.example backend/.env
```
Set the PostgreSQL connection values and, when needed, `GEMINI_API_KEY`, `SARVAM_API_KEY`, and `NAGRIK_ADMIN_API_KEY` in `backend/.env`. Keep real credentials out of tracked files. H2 is used only for supplementary automated tests; the application runs against PostgreSQL.

### 2. Start the Application
On Windows, start the backend (using the PostgreSQL endpoint in `backend/.env`) and frontend with:
```powershell
.\start-nagrik.ps1
```
The backend can be started separately with `.\backend\start-dev.ps1`. It listens on `http://localhost:8080`; health check: `GET /api/v1/health`.

### 3. Frontend (Next.js App Router)
See [frontend/README.md](frontend/README.md). The launcher starts it at `http://localhost:3000`.

### 4. PostgreSQL Database
The backend uses PostgreSQL with TLS and Spring `JdbcClient`. Versioned, checksummed migrations under `backend/src/main/resources/db/migration/` run transactionally and are serialized with a PostgreSQL advisory lock. Existing local MySQL data is not modified or automatically transferred.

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

GitHub Actions runs the backend tests and frontend build/type-check without production credentials. H2 provides supplementary test coverage; PostgreSQL Testcontainers integration tests run when Docker is available.

## Production Deployment

The existing Vercel Hobby project serves the Next.js and Spring Boot Docker services from this repository via the root `vercel.json`; retain the existing `nagrik-brown.vercel.app` domain. Vercel routes `/api/*` to the backend service and other paths to Next.js. Vercel Container Runtime and Services are Beta and are available on Hobby. Hobby includes monthly usage allowances (including 4 Active CPU hours, 360 GB-hours of provisioned memory, and 1 million function invocations); usage limits can pause deployments. Container Registry storage is listed at $0.10/GB-month, so zero recurring cost is not guaranteed. Do not enable Static IPs, Secure Compute, paid networking, or a paid plan.

The backend connects to the existing Supabase Free project using its PostgreSQL Session Pooler on port 5432 with TLS. Set database password, Gemini/Sarvam keys, and the admin key only as protected Vercel project environment variables (never `NEXT_PUBLIC_*`). No secrets belong in `vercel.json`. Supabase sessions and service packs persist outside the ephemeral containers; production disables synthetic data.

### Safety Notice
Service-pack source snapshots and manifests are stored under `backend/src/main/resources/datasets/`. The development demo dataset is explicitly synthetic. NAGRIK never makes official eligibility decisions, submits government applications, or invents undocumented requirements.

### Manual Frontend Start
```bash
cd frontend
npm install
npm run dev
```
