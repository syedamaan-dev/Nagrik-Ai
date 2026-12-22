package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.ConversationMessageEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class ConversationMessageRepository {

    private static final RowMapper<ConversationMessageEntity> MAPPER = (rs, rowNum) -> {
        ConversationMessageEntity e = new ConversationMessageEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setSender(rs.getString("sender"));
        e.setModality(rs.getString("modality"));
        e.setContent(rs.getString("content"));
        e.setOriginalTranscript(rs.getString("original_transcript"));
        e.setOriginalContent(rs.getString("original_content"));
        e.setTranslationStatus(rs.getString("translation_status"));
        e.setLanguageCode(rs.getString("language_code"));
        e.setSttProvider(rs.getString("stt_provider"));
        e.setCitationsJson(rs.getString("citations_json"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public ConversationMessageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public ConversationMessageEntity save(ConversationMessageEntity e) {
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
        }
        if (e.getCreatedAt() == null) {
            e.setCreatedAt(Instant.now());
        }
        jdbc.sql("""
                INSERT INTO conversation_messages (id, session_id, sender, modality, content,
                    original_transcript, original_content, translation_status, language_code,
                    stt_provider, citations_json, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getSender(), e.getModality(),
                        e.getContent(), e.getOriginalTranscript(), e.getOriginalContent(),
                        e.getTranslationStatus(), e.getLanguageCode(),
                        e.getSttProvider(), e.getCitationsJson(), toTimestamp(e.getCreatedAt()))
                .update();
        return e;
    }

    public Optional<ConversationMessageEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM conversation_messages WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public List<ConversationMessageEntity> findBySessionIdOrderByCreatedAtAsc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM conversation_messages WHERE session_id = ? ORDER BY created_at ASC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }
}
