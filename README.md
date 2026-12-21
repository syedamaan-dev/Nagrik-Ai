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

### Safety Notice
Service-pack source snapshots and manifests are stored under `backend/src/main/resources/datasets/`. The development demo dataset is explicitly synthetic. NAGRIK never makes official eligibility decisions, submits government applications, or invents undocumented requirements.

### Manual Frontend Start
```bash
cd frontend
npm install
npm run dev
```
