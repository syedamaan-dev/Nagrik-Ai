package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.WorkflowNodeEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class WorkflowNodeRepository {

    private static final RowMapper<WorkflowNodeEntity> MAPPER = (rs, rowNum) -> {
        WorkflowNodeEntity e = new WorkflowNodeEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setNodeKey(rs.getString("node_key"));
        e.setTitle(rs.getString("title"));
        e.setDescription(rs.getString("description"));
        e.setSequenceOrder(rs.getInt("sequence_order"));
        e.setDependsOnFactsCsv(rs.getString("depends_on_facts_csv"));
        e.setStatus(rs.getString("status"));
        e.setHoldReason(rs.getString("hold_reason"));
        e.setCanProceedIndependently(rs.getBoolean("can_proceed_independently"));
        e.setUpdatedAt(getInstant(rs, "updated_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public WorkflowNodeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public WorkflowNodeEntity save(WorkflowNodeEntity e) {
        Instant now = Instant.now();
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
            e.setUpdatedAt(now);
            insert(e);
        } else if (findById(e.getId()).isPresent()) {
            e.setUpdatedAt(now);
            jdbc.sql("""
                    UPDATE workflow_nodes
                    SET title = ?, description = ?, sequence_order = ?, depends_on_facts_csv = ?,
                        status = ?, hold_reason = ?, can_proceed_independently = ?, updated_at = ?
                    WHERE id = ?
                    """)
                    .params(e.getTitle(), e.getDescription(), e.getSequenceOrder(), e.getDependsOnFactsCsv(),
                            e.getStatus(), e.getHoldReason(), e.isCanProceedIndependently(),
                            toTimestamp(e.getUpdatedAt()), toUuid(e.getId()))
                    .update();
        } else {
            e.setUpdatedAt(now);
            insert(e);
        }
        return e;
    }

    private void insert(WorkflowNodeEntity e) {
        jdbc.sql("""
                INSERT INTO workflow_nodes (id, session_id, node_key, title, description,
                    sequence_order, depends_on_facts_csv, status, hold_reason, can_proceed_independently, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getNodeKey(), e.getTitle(),
                        e.getDescription(), e.getSequenceOrder(), e.getDependsOnFactsCsv(),
                        e.getStatus(), e.getHoldReason(), e.isCanProceedIndependently(),
                        toTimestamp(e.getUpdatedAt()))
                .update();
    }

    public Optional<WorkflowNodeEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM workflow_nodes WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public List<WorkflowNodeEntity> findBySessionIdOrderBySequenceOrderAsc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM workflow_nodes WHERE session_id = ? ORDER BY sequence_order ASC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }
}
