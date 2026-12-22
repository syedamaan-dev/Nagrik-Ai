package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.ImpactEvaluationEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class ImpactEvaluationRepository {

    private static final RowMapper<ImpactEvaluationEntity> MAPPER = (rs, rowNum) -> {
        ImpactEvaluationEntity e = new ImpactEvaluationEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setTriggerReason(rs.getString("trigger_reason"));
        e.setDecisionStatus(rs.getString("decision_status"));
        e.setMaterialDivergenceDetected(rs.getBoolean("material_divergence_detected"));
        e.setAffectedFactsCsv(rs.getString("affected_facts_csv"));
        e.setHeldNodesCsv(rs.getString("held_nodes_csv"));
        e.setRunnableNodesCsv(rs.getString("runnable_nodes_csv"));
        e.setScenariosJson(rs.getString("scenarios_json"));
        e.setExplanation(rs.getString("explanation"));
        e.setEvaluatedAt(getInstant(rs, "evaluated_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public ImpactEvaluationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public ImpactEvaluationEntity save(ImpactEvaluationEntity e) {
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
        }
        if (e.getEvaluatedAt() == null) {
            e.setEvaluatedAt(Instant.now());
        }
        jdbc.sql("""
                INSERT INTO impact_evaluations (id, session_id, trigger_reason, decision_status,
                    material_divergence_detected, affected_facts_csv, held_nodes_csv, runnable_nodes_csv,
                    scenarios_json, explanation, evaluated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getTriggerReason(), e.getDecisionStatus(),
                        e.isMaterialDivergenceDetected(), e.getAffectedFactsCsv(), e.getHeldNodesCsv(),
                        e.getRunnableNodesCsv(), e.getScenariosJson(), e.getExplanation(),
                        toTimestamp(e.getEvaluatedAt()))
                .update();
        return e;
    }

    public List<ImpactEvaluationEntity> findBySessionIdOrderByEvaluatedAtDesc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM impact_evaluations WHERE session_id = ? ORDER BY evaluated_at DESC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }

    public Optional<ImpactEvaluationEntity> findTopBySessionIdOrderByEvaluatedAtDesc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM impact_evaluations WHERE session_id = ? ORDER BY evaluated_at DESC LIMIT 1")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .optional();
    }
}
