package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class ServicePackRepository {

    private static LocalDate getLocalDate(java.sql.ResultSet rs, String col) throws java.sql.SQLException {
        Date d = rs.getDate(col);
        return d != null ? d.toLocalDate() : null;
    }

    private static Date toSqlDate(LocalDate d) {
        return d != null ? Date.valueOf(d) : null;
    }

    private static final RowMapper<ServicePackEntity> MAPPER = (rs, rowNum) -> {
        ServicePackEntity e = new ServicePackEntity();
        e.setId(getUuid(rs, "id"));
        e.setPackKey(rs.getString("pack_key"));
        e.setVersion(rs.getInt("version"));
        e.setName(rs.getString("name"));
        e.setDescription(rs.getString("description"));
        e.setServiceCategory(rs.getString("service_category"));
        e.setSynthetic(rs.getBoolean("is_synthetic"));
        e.setApprovalStatus(rs.getString("approval_status"));
        e.setSourceAuthority(rs.getString("source_authority"));
        e.setJurisdiction(rs.getString("jurisdiction"));
        e.setDepartment(rs.getString("department"));
        e.setAcademicYear(rs.getString("academic_year"));
        e.setJourneyType(rs.getString("journey_type"));
        e.setPublicationStatus(rs.getString("publication_status"));
        e.setEffectiveFrom(getLocalDate(rs, "effective_from"));
        e.setEffectiveTo(getLocalDate(rs, "effective_to"));
        e.setLastVerifiedAt(getLocalDate(rs, "last_verified_at"));
        e.setPreviousVersionId(getUuid(rs, "previous_version_id"));
        e.setSpecJson(rs.getString("spec_json"));
        e.setChecksum(rs.getString("checksum"));
        e.setPublishedAt(getInstant(rs, "published_at"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        e.setUpdatedAt(getInstant(rs, "updated_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public ServicePackRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public ServicePackEntity save(ServicePackEntity entity) {
        Instant now = Instant.now();
        if (entity.getId() == null) {
            entity.setId(UUID.randomUUID());
            if (entity.getCreatedAt() == null) entity.setCreatedAt(now);
            if (entity.getUpdatedAt() == null) entity.setUpdatedAt(now);
            insert(entity);
        } else if (findById(entity.getId()).isPresent()) {
            entity.setUpdatedAt(now);
            jdbc.sql("""
                    UPDATE service_packs
                    SET pack_key = ?, version = ?, name = ?, description = ?, service_category = ?,
                        is_synthetic = ?, approval_status = ?, source_authority = ?,
                        jurisdiction = ?, department = ?, academic_year = ?, journey_type = ?,
                        publication_status = ?, effective_from = ?, effective_to = ?, last_verified_at = ?,
                        previous_version_id = ?, spec_json = ?, checksum = ?, published_at = ?, updated_at = ?
                    WHERE id = ?
                    """)
                    .params(entity.getPackKey(), entity.getVersion(), entity.getName(),
                            entity.getDescription(), entity.getServiceCategory(), entity.isSynthetic(),
                            entity.getApprovalStatus(), entity.getSourceAuthority(),
                            entity.getJurisdiction(), entity.getDepartment(), entity.getAcademicYear(),
                            entity.getJourneyType(), entity.getPublicationStatus(),
                            toSqlDate(entity.getEffectiveFrom()), toSqlDate(entity.getEffectiveTo()),
                            toSqlDate(entity.getLastVerifiedAt()), toUuid(entity.getPreviousVersionId()),
                            entity.getSpecJson(), entity.getChecksum(), toTimestamp(entity.getPublishedAt()),
                            toTimestamp(entity.getUpdatedAt()), toUuid(entity.getId()))
                    .update();
        } else {
            if (entity.getCreatedAt() == null) entity.setCreatedAt(now);
            if (entity.getUpdatedAt() == null) entity.setUpdatedAt(now);
            insert(entity);
        }
        return entity;
    }

    private void insert(ServicePackEntity e) {
        jdbc.sql("""
                INSERT INTO service_packs (id, pack_key, version, name, description, service_category,
                    is_synthetic, approval_status, source_authority, jurisdiction, department,
                    academic_year, journey_type, publication_status, effective_from, effective_to,
                    last_verified_at, previous_version_id, spec_json, checksum, published_at,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), e.getPackKey(), e.getVersion(), e.getName(),
                        e.getDescription(), e.getServiceCategory(), e.isSynthetic(),
                        e.getApprovalStatus(), e.getSourceAuthority(),
                        e.getJurisdiction(), e.getDepartment(), e.getAcademicYear(),
                        e.getJourneyType(), e.getPublicationStatus(),
                        toSqlDate(e.getEffectiveFrom()), toSqlDate(e.getEffectiveTo()),
                        toSqlDate(e.getLastVerifiedAt()), toUuid(e.getPreviousVersionId()),
                        e.getSpecJson(), e.getChecksum(), toTimestamp(e.getPublishedAt()),
                        toTimestamp(e.getCreatedAt()), toTimestamp(e.getUpdatedAt()))
                .update();
    }

    public Optional<ServicePackEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM service_packs WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public Optional<ServicePackEntity> findByPackKeyAndVersion(String packKey, int version) {
        return jdbc.sql("SELECT * FROM service_packs WHERE pack_key = ? AND version = ?")
                .params(packKey, version)
                .query(MAPPER)
                .optional();
    }

    public List<ServicePackEntity> findByPackKeyOrderByVersionDesc(String packKey) {
        return jdbc.sql("SELECT * FROM service_packs WHERE pack_key = ? ORDER BY version DESC")
                .param(packKey)
                .query(MAPPER)
                .list();
    }

    public List<ServicePackEntity> findPublishedByPackKey(String packKey) {
        return jdbc.sql("SELECT * FROM service_packs WHERE pack_key = ? AND publication_status = 'PUBLISHED' ORDER BY version DESC")
                .param(packKey)
                .query(MAPPER)
                .list();
    }

    public List<ServicePackEntity> findByPublicationStatus(String status) {
        return jdbc.sql("SELECT * FROM service_packs WHERE publication_status = ? ORDER BY updated_at DESC")
                .param(status)
                .query(MAPPER)
                .list();
    }

    public List<ServicePackEntity> findByApprovalStatusIn(List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT * FROM service_packs WHERE approval_status IN (:statuses) ORDER BY created_at ASC")
                .param("statuses", statuses)
                .query(MAPPER)
                .list();
    }

    public List<ServicePackEntity> findAll() {
        return jdbc.sql("SELECT * FROM service_packs ORDER BY created_at ASC")
                .query(MAPPER)
                .list();
    }

    public long count() {
        Long c = jdbc.sql("SELECT COUNT(*) FROM service_packs").query(Long.class).single();
        return c != null ? c : 0L;
    }

    public void deleteById(UUID id) {
        jdbc.sql("DELETE FROM service_packs WHERE id = ?").param(toUuid(id)).update();
    }
}
