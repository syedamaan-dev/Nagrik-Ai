# NAGRIK — Development Status

**Last Updated:** 2026-12-21  
**Team:** TEAM TEKMAAN (Syed Amaan, Md Khaja Fakruddin, Abul Ala Hamza)

## Completed & Verified

- [x] **Modular Deterministic JIG Engine** (`CriticalFactMapper`, `CounterfactualOutcomeEvaluator`, `OutcomeAwareClarificationService`, `SelectiveWorkflowContainmentService`, `JourneyImpactGateEngine`) — zero LLM calls in JIG decisions.
- [x] **Configurable Service-Journey Model** (`JourneySpecDefinition`, `SyntheticJourneyCatalog`) explicitly marked `DEVELOPMENT ONLY`.
- [x] **Versioned Development Dataset** (`backend/src/main/resources/datasets/development-demo-dataset.v1.json`) with services, required/optional facts, dependencies, document metadata, workflow nodes, 5 counterfactual/positive/conflicting/unsupported test cases, and 4 negative validation cases — validated automatically by `DemoDatasetValidatorTest`.
- [x] **Spring Boot 4.0.10 (Java 25, Jackson 3) REST APIs** — all citizen, JIG, fact confirm/correct (immutable `fact_events`), clarification, case-file, voice fallback, speech synthesis, and protected admin endpoints.
- [x] **Sarvam AI & Gemini Services Hardened** — explicit HTTP connect/read timeouts via `JdkClientHttpRequestFactory`, Jackson 3 `asString()` (zero deprecation warnings), honest unconfigured fallback when API keys are absent.
- [x] **MySQL 8 Schema Migrations** — version-tracked SQL migrations under `backend/src/main/resources/db/migration/`, applied once by the development migration runner.
- [x] **Frontend Fixed & Built** — `npm install` completed, fixed TypeScript `HeadersInit` error in `frontend/src/lib/api.ts`, added `DEVELOPMENT ONLY` scenario buttons and inline `STRING` fact confirmation/correction in `/journey`, `npm run build` passed (`6/6` static pages).
- [x] **Backend Tests Passed** — `mvn -f backend/pom.xml test -B`: **19/19 passed** (`CitizenControllerHttpTest`: 3, `DemoDatasetValidatorTest`: 3, `JourneyImpactGateEngineTest`: 9, `NagrikBackendIntegrationTest`: 4).

## Remaining / External Requirements
- Configure local MySQL values (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`) and, when needed, provider/admin keys in the ignored `backend/.env`.
- Provision the MySQL schema before starting the production profile; automatic migrations are disabled in production.
- Replace `DEVELOPMENT ONLY` synthetic dataset/fixture with the official EY-approved service information pack when provided.
- Persistence currently uses Spring `JdbcClient` with MySQL-specific SQL migrations; no JPA-to-JDBC migration is pending.
