package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class ClarificationEventEntity {
    private UUID id;
    private UUID sessionId;
    private UUID impactEvaluationId;
    private String factKey;
    private String questionText;
    private String optionsJson = "[]";
    private String impactSummary;
    private String status = "OPEN";
    private String citizenResponse;
    private Instant askedAt = Instant.now();
    private Instant answeredAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public UUID getImpactEvaluationId() { return impactEvaluationId; }
    public void setImpactEvaluationId(UUID impactEvaluationId) { this.impactEvaluationId = impactEvaluationId; }
    public String getFactKey() { return factKey; }
    public void setFactKey(String factKey) { this.factKey = factKey; }
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public String getOptionsJson() { return optionsJson; }
    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }
    public String getImpactSummary() { return impactSummary; }
    public void setImpactSummary(String impactSummary) { this.impactSummary = impactSummary; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCitizenResponse() { return citizenResponse; }
    public void setCitizenResponse(String citizenResponse) { this.citizenResponse = citizenResponse; }
    public Instant getAskedAt() { return askedAt; }
    public void setAskedAt(Instant askedAt) { this.askedAt = askedAt; }
    public Instant getAnsweredAt() { return answeredAt; }
    public void setAnsweredAt(Instant answeredAt) { this.answeredAt = answeredAt; }
}
