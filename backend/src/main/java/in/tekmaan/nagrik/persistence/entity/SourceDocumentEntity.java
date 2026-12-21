package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class SourceDocumentEntity {
    private UUID id;
    private UUID servicePackId;
    private String title;
    private String documentCode;
    private String storagePath;
    private String mimeType;
    private String extractionStatus = "PENDING";
    private String rawText;
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getServicePackId() { return servicePackId; }
    public void setServicePackId(UUID servicePackId) { this.servicePackId = servicePackId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDocumentCode() { return documentCode; }
    public void setDocumentCode(String documentCode) { this.documentCode = documentCode; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public String getExtractionStatus() { return extractionStatus; }
    public void setExtractionStatus(String extractionStatus) { this.extractionStatus = extractionStatus; }
    public String getRawText() { return rawText; }
    public void setRawText(String rawText) { this.rawText = rawText; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
