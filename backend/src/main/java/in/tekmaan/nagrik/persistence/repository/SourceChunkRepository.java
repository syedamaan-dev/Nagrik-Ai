package in.tekmaan.nagrik.persistence.repository;

import in.tekmaan.nagrik.persistence.entity.SourceChunkEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

import static in.tekmaan.nagrik.persistence.repository.JdbcMappingSupport.*;

@Repository
public class SourceChunkRepository {

    private static final RowMapper<SourceChunkEntity> MAPPER = (rs, rowNum) -> {
        SourceChunkEntity e = new SourceChunkEntity();
        e.setId(getUuid(rs, "id"));
        e.setSourceDocumentId(getUuid(rs, "source_document_id"));
        e.setServicePackId(getUuid(rs, "service_pack_id"));
        e.setChunkIndex(rs.getInt("chunk_index"));
        e.setSectionRef(rs.getString("section_ref"));
        e.setContent(rs.getString("content"));
        e.setKeywordsCsv(rs.getString("keywords_csv"));
        e.setCreatedAt(getInstant(rs, "created_at"));
        return e;
    };

    private final JdbcClient jdbc;

    public SourceChunkRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public SourceChunkEntity save(SourceChunkEntity e) {
        if (e.getId() == null) {
            e.setId(UUID.randomUUID());
        }
        if (e.getCreatedAt() == null) {
            e.setCreatedAt(Instant.now());
        }
        jdbc.sql("""
                INSERT INTO source_chunks (id, source_document_id, service_pack_id, chunk_index,
                    section_ref, content, keywords_csv, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(toUuid(e.getId()), toUuid(e.getSourceDocumentId()), toUuid(e.getServicePackId()),
                        e.getChunkIndex(), e.getSectionRef(), e.getContent(), e.getKeywordsCsv(),
                        toTimestamp(e.getCreatedAt()))
                .update();
        return e;
    }

    public Optional<SourceChunkEntity> findById(UUID id) {
        return jdbc.sql("SELECT * FROM source_chunks WHERE id = ?")
                .param(toUuid(id))
                .query(MAPPER)
                .optional();
    }

    public List<SourceChunkEntity> findByServicePackId(UUID servicePackId) {
        return jdbc.sql("SELECT * FROM source_chunks WHERE service_pack_id = ? ORDER BY chunk_index ASC")
                .param(toUuid(servicePackId))
                .query(MAPPER)
                .list();
    }

    public List<SourceChunkEntity> findAll() {
        return jdbc.sql("SELECT * FROM source_chunks ORDER BY chunk_index ASC")
                .query(MAPPER)
                .list();
    }

    public void deleteById(UUID id) {
        jdbc.sql("DELETE FROM source_chunks WHERE id = ?").param(toUuid(id)).update();
    }
}
