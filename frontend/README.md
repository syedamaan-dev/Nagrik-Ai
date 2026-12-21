# NAGRIK Frontend (Next.js App Router + TypeScript + Tailwind)

Citizen-facing voice journey interface and protected administrative console for NAGRIK.

## Pages
- `/` — Landing page & Journey-Impact Gate (JIG) overview
- `/journey` — Voice & text citizen journey workspace, facts confirmation, JIG counterfactual comparison, workflow containment tracker, document checklist, mock case file, and fact-event history
- `/admin` — Admin console (service packs, sessions, cases, audit events)

## Run Locally
```bash
npm install
npm run dev
```

Set `NEXT_PUBLIC_API_BASE_URL` (defaults to `http://localhost:8080/api/v1`). Never place service-role keys or AI API keys in `NEXT_PUBLIC_*` variables.
