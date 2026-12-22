package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.FactValueType;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class CitizenFactRepository {

    private static final RowMapper<CitizenFactEntity> MAPPER = (rs, rowNum) -> {
        CitizenFactEntity e = new CitizenFactEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setFactKey(rs.getString("fact_key"));
        e.setLabel(rs.getString("label"));
        e.setValueType(FactValueType.valueOf(rs.getString("value_type")));
        e.setFactValue(rs.getString("fact_value"));
        e.setCandidateValuesJson(rs.getString("candidate_values_json"));
        e.setState(FactState.valueOf(rs.getString("state")));
        e.setCritical(rs.getBoolean("is_critical"));
        e.setSourceReference(rs.getString("source_reference"));
        e.setNotes(rs.getString("notes"));
        e.setUpdatedBy(rs.getString("updated_by"));
        e.setUpdatedAt(getInstant(rs, "updated_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public CitizenFactRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public CitizenFactEntity save(CitizenFactEntity e) {
        Instant now = Instant.now();
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
            e.setUpdatedAt(now);
            insert(e);
        } else if (findById(e.getId()).isPresent()) {
            e.setUpdatedAt(now);
            jdbc.sql("""
                    UPDATE citizen_facts
                    SET label = ?, value_type = ?, fact_value = ?, candidate_values_json = ?,
                        state = ?, is_critical = ?, source_reference = ?, notes = ?,
                        updated_by = ?, updated_at = ?
                    WHERE id = ?
                    """)
                    .params(e.getLabel(), e.getValueType().name(), e.getFactValue(),
                            e.getCandidateValuesJson(), e.getState().name(), e.isCritical(),
                            e.getSourceReference(), e.getNotes(), e.getUpdatedBy(),
                            toTimestamp(e.getUpdatedAt()), toUuid(e.getId()))
                    .update();
        } else {
            e.setUpdatedAt(now);
            insert(e);
        }
        return e;
    }

    private void insert(CitizenFactEntity e) {
        jdbc.sql("""
                INSERT INTO citizen_facts (id, session_id, fact_key, label, value_type, fact_value,
                    candidate_values_json, state, is_critical, source_reference, notes, updated_by, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getFactKey(), e.getLabel(),
                        e.getValueType().name(), e.getFactValue(), e.getCandidateValuesJson(),
                        e.getState().name(), e.isCritical(), e.getSourceReference(), e.getNotes(),
                        e.getUpdatedBy(), toTimestamp(e.getUpdatedAt()))
                .update();
    }

    public Optional<CitizenFactEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM citizen_facts WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public List<CitizenFactEntity> findBySessionIdOrderByFactKeyAsc(UUID sessionId) {
        return jdbc.sql("SELECT * FROM citizen_facts WHERE session_id = ? ORDER BY fact_key ASC")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .list();
    }

    public Optional<CitizenFactEntity> findBySessionIdAndFactKey(UUID sessionId, String factKey) {
        return jdbc.sql("SELECT * FROM citizen_facts WHERE session_id = ? AND fact_key = ?")
                .params(toUuid(sessionId), factKey)
                .query(MAPPER)
                .optional();
    }
}
