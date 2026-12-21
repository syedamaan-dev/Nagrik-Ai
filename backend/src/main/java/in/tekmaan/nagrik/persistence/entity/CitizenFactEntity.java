package in.tekmaan.nagrik.persistence.entity;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.FactValueType;
import java.time.Instant;
import java.util.UUID;

public class CitizenFactEntity {
    private UUID id;
    private UUID sessionId;
    private String factKey;
    private String label;
    private FactValueType valueType;
    private String factValue;
    private String candidateValuesJson = "[]";
    private FactState state = FactState.UNOBSERVED;
    private boolean critical;
    private String sourceReference;
    private String notes;
    private String updatedBy = "SYSTEM";
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getFactKey() { return factKey; }
    public void setFactKey(String factKey) { this.factKey = factKey; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public FactValueType getValueType() { return valueType; }
    public void setValueType(FactValueType valueType) { this.valueType = valueType; }
    public String getFactValue() { return factValue; }
    public void setFactValue(String factValue) { this.factValue = factValue; }
    public String getCandidateValuesJson() { return candidateValuesJson; }
    public void setCandidateValuesJson(String candidateValuesJson) { this.candidateValuesJson = candidateValuesJson; }
    public FactState getState() { return state; }
    public void setState(FactState state) { this.state = state; }
    public boolean isCritical() { return critical; }
    public void setCritical(boolean critical) { this.critical = critical; }
    public String getSourceReference() { return sourceReference; }
    public void setSourceReference(String sourceReference) { this.sourceReference = sourceReference; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
