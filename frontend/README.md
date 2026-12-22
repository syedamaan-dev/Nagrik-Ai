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

In local development, set `NEXT_PUBLIC_API_BASE_URL` if the backend is not at the default `http://localhost:8080/api/v1`. Production requests use the same-origin `/api/v1` path and do not need a public API-base variable. Never place service-role keys or AI API keys in `NEXT_PUBLIC_*` variables.

The root `vercel.json` defines the Next.js frontend and Java backend as Container Runtime services in the existing Vercel project. Vercel routes `/api/*` to Spring Boot and all other paths to Next.js; production browser requests remain same-origin. Do not configure backend credentials or provider keys as `NEXT_PUBLIC_*` variables.
