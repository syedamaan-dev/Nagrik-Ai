package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.FactEventEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

/**
 * Append-only immutable fact history repository.
 * Intentionally exposes NO update or delete operations.
 */
@Repository
public class FactEventRepository {

    private static final RowMapper<FactEventEntity> MAPPER = (rs, rowNum) -> {
        FactEventEntity e = new FactEventEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setFactKey(rs.getString("fact_key"));
        e.setEventType(rs.getString("event_type"));
        e.setPreviousState(rs.getString("previous_state"));
        e.setNewState(rs.getString("new_state"));
        e.setPreviousValue(rs.getString("previous_value"));
        e.setNewValue(rs.getString("new_value"));
        e.setActor(rs.getString("actor"));
        e.setReason(rs.getString("reason"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public FactEventRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public FactEventEntity save(FactEventEntity e) {
        if (e.getId() != null) {
            throw new UnsupportedOperationException("fact_events is append-only; existing events cannot be modified.");
        }
        e.setId(UUID.randomUUID());
        if (e.getCreatedAt() == null) {
            e.setCreatedAt(Instant.now());
        }
        jdbc.sql("""
                INSERT INTO fact_events (id, session_id, fact_key, event_type, previous_state,
                    new_state, previous_value, new_value, actor, reason, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getFactKey(), e.getEventType(),
                        e.getPreviousState(), e.getNewState(), e.getPreviousValue(), e.getNewValue(),
                        e.getActor(), e.getReason(), toTimestamp(e.getCreatedAt()))
                .update();
        return e;
    }

    public List<FactEventEntity> findBySessionIdOrderByCreatedAtAsc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM fact_events WHERE session_id = ? ORDER BY created_at ASC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }
}
