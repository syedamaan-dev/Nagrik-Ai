package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.SourceDocumentEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class SourceDocumentRepository {

    private static final RowMapper<SourceDocumentEntity> MAPPER = (rs, rowNum) -> {
        SourceDocumentEntity e = new SourceDocumentEntity();
        e.setId(getUuid(rs, "id"));
        e.setServicePackId(getUuid(rs, "service_pack_id"));
        e.setTitle(rs.getString("title"));
        e.setDocumentCode(rs.getString("document_code"));
        e.setStoragePath(rs.getString("storage_path"));
        e.setMimeType(rs.getString("mime_type"));
        e.setExtractionStatus(rs.getString("extraction_status"));
        e.setRawText(rs.getString("raw_text"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public SourceDocumentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public SourceDocumentEntity save(SourceDocumentEntity e) {
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
        }
        if (e.getCreatedAt() == null) {
            e.setCreatedAt(Instant.now());
        }
        jdbc.sql("""
                INSERT INTO source_documents (id, service_pack_id, title, document_code, storage_path,
                    mime_type, extraction_status, raw_text, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getServicePackId()), e.getTitle(), e.getDocumentCode(),
                        e.getStoragePath(), e.getMimeType(), e.getExtractionStatus(), e.getRawText(),
                        toTimestamp(e.getCreatedAt()))
                .update();
        return e;
    }

    public Optional<SourceDocumentEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM source_documents WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public List<SourceDocumentEntity> findByServicePackId(UUID servicePackId) {
        return jdbc.sql("SELECT * FROM source_documents WHERE service_pack_id = ? ORDER BY created_at ASC")
                .param(toUuid(servicePackId))
                .query(MAPPER)
                .list();
    }

    public List<SourceDocumentEntity> findAll() {
        return jdbc.sql("SELECT * FROM source_documents ORDER BY created_at ASC")
                .query(MAPPER)
                .list();
    }

    public void deleteById(UUID id) {
        jdbc.sql("DELETE FROM source_documents WHERE id = ?").param(toUuid(id)).update();
    }
}
