-- NAGRIK PostgreSQL schema. JSON payloads remain TEXT because the application
-- treats them as opaque serialized values and does not query inside the JSON.

CREATE TABLE IF NOT EXISTS service_packs (
    id UUID PRIMARY KEY,
    pack_key VARCHAR(128) NOT NULL,
    version INTEGER NOT NULL DEFAULT 1,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    service_category VARCHAR(100),
    is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    source_authority VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_service_packs_key_version UNIQUE (pack_key, version),
    CONSTRAINT chk_service_packs_status
        CHECK (approval_status IN ('DRAFT', 'REVIEW', 'APPROVED', 'ARCHIVED', 'SYNTHETIC_DEMO'))
);
CREATE INDEX IF NOT EXISTS idx_service_packs_status ON service_packs (approval_status);

CREATE TABLE IF NOT EXISTS source_documents (
    id UUID PRIMARY KEY,
    service_pack_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    document_code VARCHAR(100),
    storage_path VARCHAR(512),
    mime_type VARCHAR(128),
    extraction_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    raw_text TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_source_documents_pack
        FOREIGN KEY (service_pack_id) REFERENCES service_packs(id) ON DELETE CASCADE,
    CONSTRAINT chk_source_docs_status
        CHECK (extraction_status IN ('PENDING', 'EXTRACTED', 'VERIFIED', 'REJECTED'))
);
CREATE INDEX IF NOT EXISTS idx_source_documents_pack ON source_documents (service_pack_id);

CREATE TABLE IF NOT EXISTS source_chunks (
    id UUID PRIMARY KEY,
    source_document_id UUID NOT NULL,
    service_pack_id UUID NOT NULL,
    chunk_index INTEGER NOT NULL,
    section_ref VARCHAR(128),
    content TEXT NOT NULL,
    keywords_csv TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_source_chunks_doc_idx UNIQUE (source_document_id, chunk_index),
    CONSTRAINT fk_source_chunks_doc
        FOREIGN KEY (source_document_id) REFERENCES source_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_source_chunks_pack
        FOREIGN KEY (service_pack_id) REFERENCES service_packs(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_source_chunks_pack ON source_chunks (service_pack_id);
CREATE INDEX IF NOT EXISTS idx_source_chunks_doc ON source_chunks (source_document_id);

CREATE TABLE IF NOT EXISTS sessions (
    id UUID PRIMARY KEY,
    session_token VARCHAR(128) NOT NULL,
    service_pack_id UUID,
    journey_key VARCHAR(128),
    preferred_language VARCHAR(24) NOT NULL DEFAULT 'en-IN',
    channel VARCHAR(32) NOT NULL DEFAULT 'WEB_VOICE',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    current_pathway VARCHAR(255),
    citizen_display_name VARCHAR(160),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_sessions_token UNIQUE (session_token),
    CONSTRAINT fk_sessions_pack
        FOREIGN KEY (service_pack_id) REFERENCES service_packs(id) ON DELETE SET NULL,
    CONSTRAINT chk_sessions_channel CHECK (channel IN ('WEB_VOICE', 'WEB_TEXT', 'DEMO')),
    CONSTRAINT chk_sessions_status
        CHECK (status IN ('ACTIVE', 'AWAITING_CLARIFICATION', 'CONTAINED', 'READY_FOR_REVIEW', 'REFERRED', 'CLOSED'))
);
CREATE INDEX IF NOT EXISTS idx_sessions_status ON sessions (status);
CREATE INDEX IF NOT EXISTS idx_sessions_pack ON sessions (service_pack_id);

CREATE TABLE IF NOT EXISTS conversation_messages (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    sender VARCHAR(24) NOT NULL,
    modality VARCHAR(24) NOT NULL DEFAULT 'TEXT',
    content TEXT NOT NULL,
    original_transcript TEXT,
    language_code VARCHAR(24),
    stt_provider VARCHAR(64),
    citations_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_conv_messages_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_conv_sender CHECK (sender IN ('CITIZEN', 'ASSISTANT', 'SYSTEM')),
    CONSTRAINT chk_conv_modality CHECK (modality IN ('VOICE', 'TEXT', 'ACTION'))
);
CREATE INDEX IF NOT EXISTS idx_conv_messages_session ON conversation_messages (session_id, created_at);

CREATE TABLE IF NOT EXISTS citizen_facts (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    fact_key VARCHAR(128) NOT NULL,
    label VARCHAR(255) NOT NULL,
    value_type VARCHAR(32) NOT NULL,
    fact_value TEXT,
    candidate_values_json TEXT,
    state VARCHAR(32) NOT NULL DEFAULT 'UNOBSERVED',
    is_critical BOOLEAN NOT NULL DEFAULT FALSE,
    source_reference VARCHAR(128),
    notes TEXT,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'SYSTEM',
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_citizen_facts_session_key UNIQUE (session_id, fact_key),
    CONSTRAINT fk_citizen_facts_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_facts_type CHECK (value_type IN ('STRING', 'BOOLEAN', 'NUMBER', 'DATE', 'ENUM')),
    CONSTRAINT chk_facts_state
        CHECK (state IN ('UNOBSERVED', 'CANDIDATE', 'CONFIRMED', 'CONFLICTING', 'UNCERTAIN', 'NOT_APPLICABLE', 'UNSUPPORTED'))
);
CREATE INDEX IF NOT EXISTS idx_citizen_facts_session ON citizen_facts (session_id);
CREATE INDEX IF NOT EXISTS idx_citizen_facts_state ON citizen_facts (session_id, state);

CREATE TABLE IF NOT EXISTS fact_events (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    fact_key VARCHAR(128) NOT NULL,
    event_type VARCHAR(48) NOT NULL,
    previous_state VARCHAR(32),
    new_state VARCHAR(32) NOT NULL,
    previous_value TEXT,
    new_value TEXT,
    actor VARCHAR(64) NOT NULL,
    reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_fact_events_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_fact_events_session ON fact_events (session_id, created_at);

CREATE TABLE IF NOT EXISTS workflow_nodes (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    node_key VARCHAR(128) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    sequence_order INTEGER NOT NULL,
    depends_on_facts_csv TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    hold_reason TEXT,
    can_proceed_independently BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_workflow_nodes_session_key UNIQUE (session_id, node_key),
    CONSTRAINT fk_workflow_nodes_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_workflow_status
        CHECK (status IN ('PENDING', 'READY', 'IN_PROGRESS', 'COMPLETED', 'HELD', 'STOPPED', 'SKIPPED', 'REFERRED'))
);
CREATE INDEX IF NOT EXISTS idx_workflow_nodes_session ON workflow_nodes (session_id, sequence_order);

CREATE TABLE IF NOT EXISTS impact_evaluations (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    trigger_reason VARCHAR(128) NOT NULL,
    decision_status VARCHAR(48) NOT NULL,
    material_divergence_detected BOOLEAN NOT NULL DEFAULT FALSE,
    affected_facts_csv TEXT,
    held_nodes_csv TEXT,
    runnable_nodes_csv TEXT,
    scenarios_json TEXT,
    explanation TEXT,
    evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_impact_evals_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_impact_decision
        CHECK (decision_status IN ('SAFE_TO_PROCEED', 'CLARIFICATION_REQUIRED', 'CONTAINED_WITH_PARTIAL_PROGRESS', 'STOPPED_AND_REFERRED'))
);
CREATE INDEX IF NOT EXISTS idx_impact_evals_session ON impact_evaluations (session_id, evaluated_at DESC);

CREATE TABLE IF NOT EXISTS clarification_events (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    impact_evaluation_id UUID,
    fact_key VARCHAR(128) NOT NULL,
    question_text TEXT NOT NULL,
    options_json TEXT,
    impact_summary TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    citizen_response TEXT,
    asked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    answered_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_clarifications_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_clarifications_impact
        FOREIGN KEY (impact_evaluation_id) REFERENCES impact_evaluations(id) ON DELETE SET NULL,
    CONSTRAINT chk_clarification_status
        CHECK (status IN ('OPEN', 'ANSWERED', 'DISMISSED', 'ESCALATED'))
);
CREATE INDEX IF NOT EXISTS idx_clarifications_session ON clarification_events (session_id, status);

CREATE TABLE IF NOT EXISTS service_readiness_cases (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    case_reference VARCHAR(64) NOT NULL,
    readiness_status VARCHAR(48) NOT NULL DEFAULT 'DRAFT',
    pathway VARCHAR(255),
    case_payload_json TEXT,
    safety_disclaimer TEXT NOT NULL,
    referral_note TEXT,
    generated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_cases_session UNIQUE (session_id),
    CONSTRAINT uk_cases_reference UNIQUE (case_reference),
    CONSTRAINT fk_cases_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE,
    CONSTRAINT chk_cases_status
        CHECK (readiness_status IN ('DRAFT', 'PARTIAL', 'READY_FOR_CITIZEN_REVIEW', 'REFERRED_TO_HUMAN'))
);

CREATE TABLE IF NOT EXISTS audit_events (
    id UUID PRIMARY KEY,
    session_id UUID,
    actor_id VARCHAR(128),
    actor_role VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
    event_category VARCHAR(64) NOT NULL,
    event_action VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(128),
    details_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_audit_events_session
        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_events_session ON audit_events (session_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_events_category ON audit_events (event_category, created_at DESC);
