ALTER TABLE conversation_messages ADD COLUMN original_content TEXT;
ALTER TABLE conversation_messages
    ADD COLUMN translation_status VARCHAR(32) NOT NULL DEFAULT 'ORIGINAL';
