package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.SessionEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class SessionRepository {

    private static final RowMapper<SessionEntity> MAPPER = (rs, rowNum) -> {
        SessionEntity e = new SessionEntity();
        e.setId(getUuid(rs, "id"));
        e.setSessionToken(rs.getString("session_token"));
        e.setServicePackId(getUuid(rs, "service_pack_id"));
        int spv = rs.getInt("service_pack_version");
        e.setServicePackVersion(rs.wasNull() ? null : spv);
        e.setJourneyKey(rs.getString("journey_key"));
        e.setPreferredLanguage(rs.getString("preferred_language"));
        e.setChannel(rs.getString("channel"));
        e.setStatus(rs.getString("status"));
        e.setCurrentPathway(rs.getString("current_pathway"));
        e.setCitizenDisplayName(rs.getString("citizen_display_name"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        e.setUpdatedAt(getInstant(rs, "updated_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public SessionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public SessionEntity save(SessionEntity e) {
        Instant now = Instant.now();
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
            if (e.getCreatedAt() == null) e.setCreatedAt(now);
            if (e.getUpdatedAt() == null) e.setUpdatedAt(now);
            insert(e);
        } else if (findById(e.getId()).isPresent()) {
            e.setUpdatedAt(now);
            jdbc.sql("""
                    UPDATE sessions
                    SET service_pack_id = ?, service_pack_version = ?, journey_key = ?, preferred_language = ?, channel = ?,
                        status = ?, current_pathway = ?, citizen_display_name = ?, updated_at = ?
                    WHERE id = ?
                    """)
                    .params(toUuid(e.getServicePackId()), e.getServicePackVersion(), e.getJourneyKey(), e.getPreferredLanguage(),
                            e.getChannel(), e.getStatus(), e.getCurrentPathway(), e.getCitizenDisplayName(),
                            toTimestamp(e.getUpdatedAt()), toUuid(e.getId()))
                    .update();
        } else {
            if (e.getCreatedAt() == null) e.setCreatedAt(now);
            if (e.getUpdatedAt() == null) e.setUpdatedAt(now);
            insert(e);
        }
        return e;
    }

    private void insert(SessionEntity e) {
        jdbc.sql("""
                INSERT INTO sessions (id, session_token, service_pack_id, service_pack_version, journey_key, preferred_language,
                    channel, status, current_pathway, citizen_display_name, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), e.getSessionToken(), toUuid(e.getServicePackId()), e.getServicePackVersion(),
                        e.getJourneyKey(), e.getPreferredLanguage(), e.getChannel(), e.getStatus(),
                        e.getCurrentPathway(), e.getCitizenDisplayName(),
                        toTimestamp(e.getCreatedAt()), toTimestamp(e.getUpdatedAt()))
                .update();
    }

    public Optional<SessionEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM sessions WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public Optional<SessionEntity> findBySessionToken(String sessionToken) {
        return jdbc.sql("SELECT * FROM sessions WHERE session_token = ?")
                .param(sessionToken)
                .query(MAPPER)
                .optional();
    }

    public List<SessionEntity> findAll() {
        return jdbc.sql("SELECT * FROM sessions ORDER BY created_at DESC")
                .query(MAPPER)
                .list();
    }

    public void deleteById(UUID id) {
        jdbc.sql("DELETE FROM sessions WHERE id = ?").param(toUuid(id)).update();
    }
}
