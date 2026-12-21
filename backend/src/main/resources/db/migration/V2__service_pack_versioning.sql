-- NAGRIK — Versioned MySQL 8 Schema Migration V2
-- Adds service-pack versioning, lifecycle metadata, effective dates, checksum,
-- rollback link, full validated spec JSON, and session-bound pack version.
-- Safe upgrade migration: adds columns without dropping existing tables or data.

ALTER TABLE service_packs ADD COLUMN jurisdiction VARCHAR(128);
ALTER TABLE service_packs ADD COLUMN department VARCHAR(255);
ALTER TABLE service_packs ADD COLUMN academic_year VARCHAR(32);
ALTER TABLE service_packs ADD COLUMN journey_type VARCHAR(32) DEFAULT 'OTHER';
ALTER TABLE service_packs ADD COLUMN publication_status VARCHAR(32) DEFAULT 'DRAFT';
ALTER TABLE service_packs ADD COLUMN effective_from DATE;
ALTER TABLE service_packs ADD COLUMN effective_to DATE;
ALTER TABLE service_packs ADD COLUMN last_verified_at DATE;
ALTER TABLE service_packs ADD COLUMN previous_version_id CHAR(36);
ALTER TABLE service_packs ADD COLUMN spec_json LONGTEXT;
ALTER TABLE service_packs ADD COLUMN checksum VARCHAR(64);
ALTER TABLE service_packs ADD COLUMN published_at DATETIME(6);

CREATE INDEX idx_service_packs_pub_status ON service_packs (publication_status, pack_key);

ALTER TABLE sessions ADD COLUMN service_pack_version INT;
