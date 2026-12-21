-- NAGRIK — Versioned MySQL 8 Schema Migration V1
-- Engine: InnoDB | Charset: utf8mb4 | UUIDs: CHAR(36) | Timestamps: DATETIME(6) UTC
-- Compatible with MySQL 8.x and H2 MODE=MySQL (used strictly for isolated tests).

CREATE TABLE IF NOT EXISTS service_packs (
    id CHAR(36) NOT NULL,
    pack_key VARCHAR(128) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    service_category VARCHAR(100),
    is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    source_authority VARCHAR(255),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_packs_key_version (pack_key, version),
    INDEX idx_service_packs_status (approval_status),
    CONSTRAINT chk_service_packs_status CHECK (approval_status IN ('DRAFT', 'REVIEW', 'APPROVED', 'ARCHIVED', 'SYNTHETIC_DEMO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS source_documents (
    id CHAR(36) NOT NULL,
    service_pack_id CHAR(36) NOT NULL,
    title VARCHAR(255) NOT NULL,
    document_code VARCHAR(100),
    storage_path VARCHAR(512),
    mime_type VARCHAR(128),
    extraction_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    raw_text LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_source_documents_pack (service_pack_id),
    CONSTRAINT fk_source_documents_pack FOREIGN KEY (service_pack_id) REFERENCES service_packs(id) ON DELETE CASCADE,
    CONSTRAINT chk_source_docs_status CHECK (extraction_status IN ('PENDING', 'EXTRACTED', 'VERIFIED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS source_chunks (
    id CHAR(36) NOT NULL,
    source_document_id CHAR(36) NOT NULL,
    service_pack_id CHAR(36) NOT NULL,
    chunk_index INT NOT NULL,
    section_ref VARCHAR(128),
    content LONGTEXT NOT NULL,
    keywords_csv TEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_source_chunks_doc_idx (source_document_id, chunk_index),
    INDEX idx_source_chunks_pack (service_pack_id),
    INDEX idx_source_chunks_doc (source_document_id),
    CONSTRAINT fk_source_chunks_doc FOREIGN KEY (source_document_id) REFERENCES source_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_source_chunks_pack FOREIGN KEY (service_pack_id) REFERENCES service_packs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sessions (
    id CHAR(36) NOT NULL,
    session_token VARCHAR(128) NOT NULL,
    service_pack_id CHAR(36),
    journey_key VARCHAR(128),
    preferred_language VARCHAR(24) NOT NULL DEFAULT 'en-IN',
    channel VARCHAR(32) NOT NULL DEFAULT 'WEB_VOICE',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    current_pathway VARCHAR(255),
    citizen_display_name VARCHAR(160),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sessions_token (session_token),
    INDEX idx_sessions_status (status),
    INDEX idx_sessions_pack (service_pack_id),
    CONSTRAINT fk_sessions_pack FOREIGN KEY (service_pack_id) REFERENCES service_packs(id) ON DELETE SET NULL,
    CONSTRAINT chk_sessions_channel CHECK (channel IN ('WEB_VOICE', 'WEB_TEXT', 'DEMO')),
    CONSTRAINT chk_sessions_status CHECK (status IN ('ACTIVE', 'AWAITING_CLARIFICATION', 'CONTAINED', 'READY_FOR_REVIEW', 'REFERRED', 'CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS conversation_messages (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    sender VARCHAR(24) NOT NULL,
    modality VARCHAR(24) NOT NULL DEFAULT 'TEXT',
    content LONGTEXT NOT NULL,
    original_transcript LONGTEXT,
    language_code VARCHAR(24),
    stt_provider VARCHAR(64),
    citations_json LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_conv_messages_session (session_id, created_at),
    CONSTRAINT fk_conv_messages_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_conv_sender CHECK (sender IN ('CITIZEN', 'ASSISTANT', 'SYSTEM')),
    CONSTRAINT chk_conv_modality CHECK (modality IN ('VOICE', 'TEXT', 'ACTION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS citizen_facts (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    fact_key VARCHAR(128) NOT NULL,
    label VARCHAR(255) NOT NULL,
    value_type VARCHAR(32) NOT NULL,
    fact_value TEXT,
    candidate_values_json LONGTEXT,
    state VARCHAR(32) NOT NULL DEFAULT 'UNOBSERVED',
    is_critical BOOLEAN NOT NULL DEFAULT FALSE,
    source_reference VARCHAR(128),
    notes TEXT,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'SYSTEM',
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_citizen_facts_session_key (session_id, fact_key),
    INDEX idx_citizen_facts_session (session_id),
    INDEX idx_citizen_facts_state (session_id, state),
    CONSTRAINT fk_citizen_facts_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_facts_type CHECK (value_type IN ('STRING', 'BOOLEAN', 'NUMBER', 'DATE', 'ENUM')),
    CONSTRAINT chk_facts_state CHECK (state IN ('UNOBSERVED', 'CANDIDATE', 'CONFIRMED', 'CONFLICTING', 'UNCERTAIN', 'NOT_APPLICABLE', 'UNSUPPORTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Append-only immutable fact history
CREATE TABLE IF NOT EXISTS fact_events (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    fact_key VARCHAR(128) NOT NULL,
    event_type VARCHAR(48) NOT NULL,
    previous_state VARCHAR(32),
    new_state VARCHAR(32) NOT NULL,
    previous_value TEXT,
    new_value TEXT,
    actor VARCHAR(64) NOT NULL,
    reason TEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_fact_events_session (session_id, created_at),
    CONSTRAINT fk_fact_events_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workflow_nodes (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    node_key VARCHAR(128) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    sequence_order INT NOT NULL,
    depends_on_facts_csv TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    hold_reason TEXT,
    can_proceed_independently BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_workflow_nodes_session_key (session_id, node_key),
    INDEX idx_workflow_nodes_session (session_id, sequence_order),
    CONSTRAINT fk_workflow_nodes_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_workflow_status CHECK (status IN ('PENDING', 'READY', 'IN_PROGRESS', 'COMPLETED', 'HELD', 'STOPPED', 'SKIPPED', 'REFERRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS impact_evaluations (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    trigger_reason VARCHAR(128) NOT NULL,
    decision_status VARCHAR(48) NOT NULL,
    material_divergence_detected BOOLEAN NOT NULL DEFAULT FALSE,
    affected_facts_csv TEXT,
    held_nodes_csv TEXT,
    runnable_nodes_csv TEXT,
    scenarios_json LONGTEXT,
    explanation TEXT,
    evaluated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_impact_evals_session (session_id, evaluated_at DESC),
    CONSTRAINT fk_impact_evals_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_impact_decision CHECK (decision_status IN ('SAFE_TO_PROCEED', 'CLARIFICATION_REQUIRED', 'CONTAINED_WITH_PARTIAL_PROGRESS', 'STOPPED_AND_REFERRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS clarification_events (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    impact_evaluation_id CHAR(36),
    fact_key VARCHAR(128) NOT NULL,
    question_text TEXT NOT NULL,
    options_json LONGTEXT,
    impact_summary TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    citizen_response TEXT,
    asked_at DATETIME(6) NOT NULL,
    answered_at DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_clarifications_session (session_id, status),
    CONSTRAINT fk_clarifications_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_clarifications_impact FOREIGN KEY (impact_evaluation_id) REFERENCES impact_evaluations(id) ON DELETE SET NULL,
    CONSTRAINT chk_clarification_status CHECK (status IN ('OPEN', 'ANSWERED', 'DISMISSED', 'ESCALATED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS service_readiness_cases (
    id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    case_reference VARCHAR(64) NOT NULL,
    readiness_status VARCHAR(48) NOT NULL DEFAULT 'DRAFT',
    pathway VARCHAR(255),
    case_payload_json LONGTEXT,
    safety_disclaimer TEXT NOT NULL,
    referral_note TEXT,
    generated_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cases_session (session_id),
    UNIQUE KEY uk_cases_reference (case_reference),
    CONSTRAINT fk_cases_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_cases_status CHECK (readiness_status IN ('DRAFT', 'PARTIAL', 'READY_FOR_CITIZEN_REVIEW', 'REFERRED_TO_HUMAN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Append-only immutable audit log
CREATE TABLE IF NOT EXISTS audit_events (
    id CHAR(36) NOT NULL,
    session_id CHAR(36),
    actor_id VARCHAR(128),
    actor_role VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
    event_category VARCHAR(64) NOT NULL,
    event_action VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(128),
    details_json LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_audit_events_session (session_id, created_at DESC),
    INDEX idx_audit_events_category (event_category, created_at DESC),
    CONSTRAINT fk_audit_events_session FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
