ALTER TABLE sessions
    ALTER COLUMN current_pathway TYPE TEXT USING current_pathway::TEXT;
ALTER TABLE service_readiness_cases
    ALTER COLUMN pathway TYPE TEXT USING pathway::TEXT;
