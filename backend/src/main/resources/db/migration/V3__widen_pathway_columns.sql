-- NAGRIK — Versioned MySQL 8 Schema Migration V3
-- Widens pathway columns to TEXT to accommodate real multi-fact government
-- service packs (e.g., Telangana ePASS 2026-27 with 13 critical facts).

ALTER TABLE sessions MODIFY COLUMN current_pathway TEXT;
ALTER TABLE service_readiness_cases MODIFY COLUMN pathway TEXT;
