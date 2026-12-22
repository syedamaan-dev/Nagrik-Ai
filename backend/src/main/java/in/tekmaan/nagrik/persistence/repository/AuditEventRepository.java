package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.AuditEventEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

/**
 * Append-only immutable audit event repository.
 * Intentionally exposes NO update or delete operations.
 */
@Repository
public class AuditEventRepository {

    private static final RowMapper<AuditEventEntity> MAPPER = (rs, rowNum) -> {
        AuditEventEntity e = new AuditEventEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setActorId(rs.getString("actor_id"));
        e.setActorRole(rs.getString("actor_role"));
        e.setEventCategory(rs.getString("event_category"));
        e.setEventAction(rs.getString("event_action"));
        e.setResourceType(rs.getString("resource_type"));
        e.setResourceId(rs.getString("resource_id"));
        e.setDetailsJson(rs.getString("details_json"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public AuditEventRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public AuditEventEntity save(AuditEventEntity e) {
        if (e.getId() != null) {
            throw new UnsupportedOperationException("audit_events is append-only; existing audit events cannot be modified.");
        }
        e.setId(UUID.randomUUID());
        if (e.getCreatedAt() == null) {
            e.setCreatedAt(Instant.now());
        }
        jdbc.sql("""
                INSERT INTO audit_events (id, session_id, actor_id, actor_role, event_category,
                    event_action, resource_type, resource_id, details_json, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getActorId(), e.getActorRole(),
                        e.getEventCategory(), e.getEventAction(), e.getResourceType(),
                        e.getResourceId(), e.getDetailsJson(), toTimestamp(e.getCreatedAt()))
                .update();
        return e;
    }

    public List<AuditEventEntity> findBySessionIdOrderByCreatedAtDesc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM audit_events WHERE session_id = ? ORDER BY created_at DESC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }

    public List<AuditEventEntity> findTop100ByOrderByCreatedAtDesc() {
        return jdbc.sql("SELECT * FROM audit_events ORDER BY created_at DESC LIMIT 100")
                .query(MAPPER)
                .list();
    }
}
