package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.ServiceReadinessCaseEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class ServiceReadinessCaseRepository {

    private static final RowMapper<ServiceReadinessCaseEntity> MAPPER = (rs, rowNum) -> {
        ServiceReadinessCaseEntity e = new ServiceReadinessCaseEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionId(getUuid(rs, "session_id"));
        e.setCaseReference(rs.getString("case_reference"));
        e.setReadinessStatus(rs.getString("readiness_status"));
        e.setPathway(rs.getString("pathway"));
        e.setCasePayloadJson(rs.getString("case_payload_json"));
        e.setSafetyDisclaimer(rs.getString("safety_disclaimer"));
        e.setReferralNote(rs.getString("referral_note"));
        e.setGeneratedAt(getInstant(rs, "generated_at"));
        e.setUpdatedAt(getInstant(rs, "updated_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public ServiceReadinessCaseRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public ServiceReadinessCaseEntity save(ServiceReadinessCaseEntity e) {
        Instant now = Instant.now();
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
            if (e.getGeneratedAt() == null) e.setGeneratedAt(now);
            e.setUpdatedAt(now);
            insert(e);
        } else if (findById(e.getId()).isPresent()) {
            e.setUpdatedAt(now);
            jdbc.sql("""
                    UPDATE service_readiness_cases
                    SET readiness_status = ?, pathway = ?, case_payload_json = ?,
                        safety_disclaimer = ?, referral_note = ?, updated_at = ?
                    WHERE id = ?
                    """)
                    .params(e.getReadinessStatus(), e.getPathway(), e.getCasePayloadJson(),
                            e.getSafetyDisclaimer(), e.getReferralNote(),
                            toTimestamp(e.getUpdatedAt()), toUuid(e.getId()))
                    .update();
        } else {
            if (e.getGeneratedAt() == null) e.setGeneratedAt(now);
            e.setUpdatedAt(now);
            insert(e);
        }
        return e;
    }

    private void insert(ServiceReadinessCaseEntity e) {
        jdbc.sql("""
                INSERT INTO service_readiness_cases (id, session_id, case_reference, readiness_status,
                    pathway, case_payload_json, safety_disclaimer, referral_note, generated_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSessionId()), e.getCaseReference(),
                        e.getReadinessStatus(), e.getPathway(), e.getCasePayloadJson(),
                        e.getSafetyDisclaimer(), e.getReferralNote(),
                        toTimestamp(e.getGeneratedAt()), toTimestamp(e.getUpdatedAt()))
                .update();
    }

    public Optional<ServiceReadinessCaseEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM service_readiness_cases WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public Optional<ServiceReadinessCaseEntity> findBySessionId(UUID sessionId) {
        return jdbc.sql("SELECT * FROM service_readiness_cases WHERE session_id = ?")
                .param(toUuid(sessionId))
                .query(MAPPER)
                .optional();
    }

    public Optional<ServiceReadinessCaseEntity> findByCaseReference(String caseReference) {
        return jdbc.sql("SELECT * FROM service_readiness_cases WHERE case_reference = ?")
                .param(caseReference)
                .query(MAPPER)
                .optional();
    }

    public List<ServiceReadinessCaseEntity> findAll() {
        return jdbc.sql("SELECT * FROM service_readiness_cases ORDER BY updated_at DESC")
                .query(MAPPER)
                .list();
    }
}
