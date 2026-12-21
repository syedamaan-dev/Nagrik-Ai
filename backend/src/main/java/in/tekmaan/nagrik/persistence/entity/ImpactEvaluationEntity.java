package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class ImpactEvaluationEntity {
    private UUID id;
    private UUID sessionId;
    private String triggerReason;
    private String decisionStatus;
    private boolean materialDivergenceDetected;
    private String affectedFactsCsv;
    private String heldNodesCsv;
    private String runnableNodesCsv;
    private String scenariosJson = "[]";
    private String explanation;
    private Instant evaluatedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getTriggerReason() { return triggerReason; }
    public void setTriggerReason(String triggerReason) { this.triggerReason = triggerReason; }
    public String getDecisionStatus() { return decisionStatus; }
    public void setDecisionStatus(String decisionStatus) { this.decisionStatus = decisionStatus; }
    public boolean isMaterialDivergenceDetected() { return materialDivergenceDetected; }
    public void setMaterialDivergenceDetected(boolean materialDivergenceDetected) { this.materialDivergenceDetected = materialDivergenceDetected; }
    public String getAffectedFactsCsv() { return affectedFactsCsv; }
    public void setAffectedFactsCsv(String affectedFactsCsv) { this.affectedFactsCsv = affectedFactsCsv; }
    public String getHeldNodesCsv() { return heldNodesCsv; }
    public void setHeldNodesCsv(String heldNodesCsv) { this.heldNodesCsv = heldNodesCsv; }
    public String getRunnableNodesCsv() { return runnableNodesCsv; }
    public void setRunnableNodesCsv(String runnableNodesCsv) { this.runnableNodesCsv = runnableNodesCsv; }
    public String getScenariosJson() { return scenariosJson; }
    public void setScenariosJson(String scenariosJson) { this.scenariosJson = scenariosJson; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public Instant getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(Instant evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
