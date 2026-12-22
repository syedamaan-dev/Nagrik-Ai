package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class ConversationMessageEntity {
    private UUID id;
    private UUID sessionId;
    private String sender;
    private String modality = "TEXT";
    private String content;
    private String originalTranscript;
    private String originalContent;
    private String translationStatus = "ORIGINAL";
    private String languageCode;
    private String sttProvider;
    private String citationsJson = "[]";
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }
    public String getModality() { return modality; }
    public void setModality(String modality) { this.modality = modality; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getOriginalTranscript() { return originalTranscript; }
    public void setOriginalTranscript(String originalTranscript) { this.originalTranscript = originalTranscript; }
    public String getOriginalContent() { return originalContent; }
    public void setOriginalContent(String originalContent) { this.originalContent = originalContent; }
    public String getTranslationStatus() { return translationStatus; }
    public void setTranslationStatus(String translationStatus) { this.translationStatus = translationStatus; }
    public String getLanguageCode() { return languageCode; }
    public void setLanguageCode(String languageCode) { this.languageCode = languageCode; }
    public String getSttProvider() { return sttProvider; }
    public void setSttProvider(String sttProvider) { this.sttProvider = sttProvider; }
    public String getCitationsJson() { return citationsJson; }
    public void setCitationsJson(String citationsJson) { this.citationsJson = citationsJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
