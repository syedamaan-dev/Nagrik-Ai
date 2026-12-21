package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class ServiceReadinessCaseEntity {
    private UUID id;
    private UUID sessionId;
    private String caseReference;
    private String readinessStatus = "DRAFT";
    private String pathway;
    private String casePayloadJson = "{}";
    private String safetyDisclaimer;
    private String referralNote;
    private Instant generatedAt = Instant.now();
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getCaseReference() { return caseReference; }
    public void setCaseReference(String caseReference) { this.caseReference = caseReference; }
    public String getReadinessStatus() { return readinessStatus; }
    public void setReadinessStatus(String readinessStatus) { this.readinessStatus = readinessStatus; }
    public String getPathway() { return pathway; }
    public void setPathway(String pathway) { this.pathway = pathway; }
    public String getCasePayloadJson() { return casePayloadJson; }
    public void setCasePayloadJson(String casePayloadJson) { this.casePayloadJson = casePayloadJson; }
    public String getSafetyDisclaimer() { return safetyDisclaimer; }
    public void setSafetyDisclaimer(String safetyDisclaimer) { this.safetyDisclaimer = safetyDisclaimer; }
    public String getReferralNote() { return referralNote; }
    public void setReferralNote(String referralNote) { this.referralNote = referralNote; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
