package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.ClarificationEventEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class ClarificationEventRepository {

    private static final RowMapper<ClarificationEventEntity> MAPPER = (rs, rowNum) -> {
        ClarificationEventEntity e = new ClarificationEventEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setImpactEvaluationId(getUuid(rs, "impact_evaluation_id"));
        e.setFactKey(rs.getString("fact_key"));
        e.setQuestionText(rs.getString("question_text"));
        e.setOptionsJson(rs.getString("options_json"));
        e.setImpactSummary(rs.getString("impact_summary"));
        e.setStatus(rs.getString("status"));
        e.setCitizenResponse(rs.getString("citizen_response"));
        e.setAskedAt(getInstant(rs, "asked_at"));
        e.setAnsweredAt(getInstant(rs, "answered_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public ClarificationEventRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public ClarificationEventEntity save(ClarificationEventEntity e) {
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
            if (e.getAskedAt() == null) e.setAskedAt(Instant.now());
            insert(e);
        } else if (findById(e.getId()).isPresent()) {
            jdbc.sql("""
                    UPDATE clarification_events
                    SET impact_evaluation_id = ?, fact_key = ?, question_text = ?, options_json = ?,
                        impact_summary = ?, status = ?, citizen_response = ?, asked_at = ?, answered_at = ?
                    WHERE id = ?
                    """)
                    .params(toUuid(e.getImpactEvaluationId()), e.getFactKey(), e.getQuestionText(),
                            e.getOptionsJson(), e.getImpactSummary(), e.getStatus(), e.getCitizenResponse(),
                            toTimestamp(e.getAskedAt()), toTimestamp(e.getAnsweredAt()), toUuid(e.getId()))
                    .update();
        } else {
            if (e.getAskedAt() == null) e.setAskedAt(Instant.now());
            insert(e);
        }
        return e;
    }

    private void insert(ClarificationEventEntity e) {
        jdbc.sql("""
                INSERT INTO clarification_events (id, session_id, impact_evaluation_id, fact_key,
                    question_text, options_json, impact_summary, status, citizen_response, asked_at, answered_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), toUuid(e.getImpactEvaluationId()),
                        e.getFactKey(), e.getQuestionText(), e.getOptionsJson(), e.getImpactSummary(),
                        e.getStatus(), e.getCitizenResponse(), toTimestamp(e.getAskedAt()), toTimestamp(e.getAnsweredAt()))
                .update();
    }

    public Optional<ClarificationEventEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM clarification_events WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public List<ClarificationEventEntity> findBySessionIdOrderByAskedAtDesc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM clarification_events WHERE session_id = ? ORDER BY asked_at DESC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }

    public List<ClarificationEventEntity> findBySessionIdAndStatus(UUID sessionId, String status) {
        return jdbc.sql("SELECT * FROM clarification_events WHERE session_id = ? AND status = ? ORDER BY asked_at ASC")
                .params(toUuid(sessionId), status)
                .query(MAPPER)
                .list();
    }
}
