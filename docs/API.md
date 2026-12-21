# NAGRIK REST API Reference (`/api/v1`)

## Health & Discovery
- `GET /api/v1/health` — Returns backend status, MySQL connectivity, and whether Sarvam AI and Gemini are configured.
- `GET /api/v1/service-packs` — Lists visible service packs (`APPROVED` and `SYNTHETIC_DEMO`).

## Citizen Journey Endpoints
- `POST /api/v1/sessions` — Create a new citizen journey session.
- `GET /api/v1/sessions/{sessionId}` — Fetch full snapshot (session, messages, facts, fact events, workflow nodes, latest JIG impact evaluation, open clarifications, case file).
- `GET /api/v1/sessions/{sessionId}/messages` — Fetch conversation message history.
- `POST /api/v1/sessions/{sessionId}/turns/text` — Submit a text turn (safety check → bounded Gemini extraction → RAG citations → deterministic JIG evaluation).
- `POST /api/v1/text/turn` — Canonical text turn endpoint (body includes `sessionId`, `text`, optional `languageCode`).
- `POST /api/v1/sessions/{sessionId}/turns/voice` — Upload audio (`multipart/form-data`, `file`) for Sarvam AI `saaras:v4` transcription + turn processing.
- `POST /api/v1/voice/turn` — Canonical voice turn endpoint (`multipart/form-data` with `sessionId` and `file`).
- `GET /api/v1/sessions/{sessionId}/facts` — Fetch structured facts and states (`UNOBSERVED`, `CANDIDATE`, `CONFIRMED`, `CONFLICTING`, `UNCERTAIN`, `NOT_APPLICABLE`, `UNSUPPORTED`).
- `PATCH /api/v1/sessions/{sessionId}/facts/{factKey}` — Confirm, correct, or mark a fact state (validates via `CriticalFactMapper`, logs append-only `fact_events`, and re-runs JIG).
- `POST /api/v1/facts/{factId}/confirm` — Confirm a fact by its UUID (creates immutable `CONFIRMED` fact event and re-runs JIG).
- `POST /api/v1/facts/{factId}/correct` — Correct a fact by its UUID (creates immutable `CORRECTED` fact event and re-runs JIG).
- `POST /api/v1/sessions/{sessionId}/evaluate-impact` — Manually trigger deterministic JIG evaluation for a session.
- `POST /api/v1/journeys/evaluate` — Evaluate a journey specification deterministically (by `sessionId` or explicit candidate fact map).
- `POST /api/v1/sessions/{sessionId}/clarifications/answer` — Submit answer to an outcome-aware clarification prompt by fact key.
- `POST /api/v1/clarifications/{clarificationId}/answer` — Submit answer to a clarification event by its UUID.
- `GET /api/v1/sessions/{sessionId}/case-file` — Retrieve synchronized service-readiness case file for a session.
- `GET /api/v1/cases/{caseId}` — Retrieve a service-readiness case file by UUID or case reference (e.g. `NGR-...`).
- `POST /api/v1/speech/synthesize` — Synthesize speech via Sarvam AI `bulbul:v3`.

## Administrative Endpoints (`ROLE_ADMIN`)
Authenticate with `X-Admin-Key: <NAGRIK_ADMIN_API_KEY>` (or `X-Dev-Role: dev-admin` in dev profile only).
- `GET /api/v1/admin/service-packs` — List all service packs.
- `POST /api/v1/admin/service-packs` — Create a new service pack version.
- `GET /api/v1/admin/sessions` — Inspect all sessions.
- `GET /api/v1/admin/cases` — List generated case files.
- `GET /api/v1/admin/audit-events` — View append-only audit log.
