package in.tekmaan.nagrik.persistence.entity;

import java.time.Instant;
import java.util.UUID;

public class SessionEntity {
    private UUID id;
    private String sessionToken;
    private UUID servicePackId;
    private Integer servicePackVersion;
    private String journeyKey;
    private String preferredLanguage = "en-IN";
    private String channel = "WEB_VOICE";
    private String status = "ACTIVE";
    private String currentPathway;
    private String citizenDisplayName;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getSessionToken() { return sessionToken; }
    public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }
    public UUID getServicePackId() { return servicePackId; }
    public void setServicePackId(UUID servicePackId) { this.servicePackId = servicePackId; }
    public Integer getServicePackVersion() { return servicePackVersion; }
    public void setServicePackVersion(Integer servicePackVersion) { this.servicePackVersion = servicePackVersion; }
    public String getJourneyKey() { return journeyKey; }
    public void setJourneyKey(String journeyKey) { this.journeyKey = journeyKey; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public void setPreferredLanguage(String preferredLanguage) { this.preferredLanguage = preferredLanguage; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCurrentPathway() { return currentPathway; }
    public void setCurrentPathway(String currentPathway) { this.currentPathway = currentPathway; }
    public String getCitizenDisplayName() { return citizenDisplayName; }
    public void setCitizenDisplayName(String citizenDisplayName) { this.citizenDisplayName = citizenDisplayName; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
