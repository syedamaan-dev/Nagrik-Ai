package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class SourceChunkEntity {
    private UUID id;
    private UUID sourceDocumentId;
    private UUID servicePackId;
    private int chunkIndex;
    private String sectionRef;
    private String content;
    private String keywordsCsv;
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSourceDocumentId() { return sourceDocumentId; }
    public void setSourceDocumentId(UUID sourceDocumentId) { this.sourceDocumentId = sourceDocumentId; }
    public UUID getServicePackId() { return servicePackId; }
    public void setServicePackId(UUID servicePackId) { this.servicePackId = servicePackId; }
    public int getChunkIndex() { return chunkIndex; }
    public void setChunkIndex(int chunkIndex) { this.chunkIndex = chunkIndex; }
    public String getSectionRef() { return sectionRef; }
    public void setSectionRef(String sectionRef) { this.sectionRef = sectionRef; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getKeywordsCsv() { return keywordsCsv; }
    public void setKeywordsCsv(String keywordsCsv) { this.keywordsCsv = keywordsCsv; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
