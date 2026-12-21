package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class WorkflowNodeEntity {
    private UUID id;
    private UUID sessionId;
    private String nodeKey;
    private String title;
    private String description;
    private int sequenceOrder;
    private String dependsOnFactsCsv;
    private String status = "PENDING";
    private String holdReason;
    private boolean canProceedIndependently;
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getNodeKey() { return nodeKey; }
    public void setNodeKey(String nodeKey) { this.nodeKey = nodeKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getSequenceOrder() { return sequenceOrder; }
    public void setSequenceOrder(int sequenceOrder) { this.sequenceOrder = sequenceOrder; }
    public String getDependsOnFactsCsv() { return dependsOnFactsCsv; }
    public void setDependsOnFactsCsv(String dependsOnFactsCsv) { this.dependsOnFactsCsv = dependsOnFactsCsv; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getHoldReason() { return holdReason; }
    public void setHoldReason(String holdReason) { this.holdReason = holdReason; }
    public boolean isCanProceedIndependently() { return canProceedIndependently; }
    public void setCanProceedIndependently(boolean canProceedIndependently) { this.canProceedIndependently = canProceedIndependently; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
