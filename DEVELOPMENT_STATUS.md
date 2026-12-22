# NAGRIK — Development Status

**Last Updated:** 2026-12-22
**Team:** TEAM TEKMAAN (Syed Amaan, Md Khaja Fakruddin, Abul Ala Hamza)

## Completed & Verified

- [x] **Modular Deterministic JIG Engine** (`CriticalFactMapper`, `CounterfactualOutcomeEvaluator`, `OutcomeAwareClarificationService`, `SelectiveWorkflowContainmentService`, `JourneyImpactGateEngine`) — zero LLM calls in JIG decisions.
- [x] **Configurable Service-Journey Model** (`JourneySpecDefinition`, `SyntheticJourneyCatalog`) explicitly marked `DEVELOPMENT ONLY`.
- [x] **Versioned Development Dataset** (`backend/src/main/resources/datasets/development-demo-dataset.v1.json`) with services, required/optional facts, dependencies, document metadata, workflow nodes, 5 counterfactual/positive/conflicting/unsupported test cases, and 4 negative validation cases — validated automatically by `DemoDatasetValidatorTest`.
- [x] **Spring Boot 4.0.10 (Java 25, Jackson 3) REST APIs** — all citizen, JIG, fact confirm/correct (immutable `fact_events`), clarification, case-file, voice fallback, speech synthesis, and protected admin endpoints.
- [x] **Sarvam AI & Gemini Services Hardened** — explicit HTTP connect/read timeouts via `JdkClientHttpRequestFactory`, Jackson 3 `asString()` (zero deprecation warnings), honest unconfigured fallback when API keys are absent.
- [x] **PostgreSQL Migration Code** — PostgreSQL schema migrations with UUID and timezone-aware timestamps, checksum verification, a transaction boundary, and advisory locking.
- [x] **Frontend Fixed & Built** — `npm install` completed, fixed TypeScript `HeadersInit` error in `frontend/src/lib/api.ts`, added `DEVELOPMENT ONLY` scenario buttons and inline `STRING` fact confirmation/correction in `/journey`, `npm run build` passed (`7/7` static pages).
- [x] **Backend Tests Passed** — `backend/mvnw -B -ntp test`: **46 passed, 3 PostgreSQL Testcontainers tests skipped because Docker is unavailable**, including HTTP, dataset validation, Telangana ePASS pack, JIG, persistence, speech, and integration tests.

## Remaining / External Requirements
- Configure PostgreSQL values (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_SSL_MODE`) and, when needed, provider/admin keys in the ignored `backend/.env`.
- Selected the existing Free Supabase project after verifying its plan. It is in `eu-west-1` (not Mumbai); the Session Pooler endpoint is configured in `backend/src/main/resources/application-prod.yml` through environment variables. Vercel Services/Container Runtime configuration targets the existing Hobby project. CLI/project linkage and current Vercel usage could not be verified in this workspace. Protected DB-password entry, approved-pack transfer, deployment, and real-provider verification remain outstanding. No credentials are stored in the repository.
- The development demo dataset remains synthetic; the versioned Telangana ePASS pack is a separate, source-manifested service pack.
- Persistence continues to use Spring `JdbcClient`; no JPA migration is involved. The existing local MySQL data directory is retained untouched as a fallback.
