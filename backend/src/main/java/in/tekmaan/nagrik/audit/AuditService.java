package in.tekmaan.nagrik.audit;

import tools.jackson.databind.ObjectMapper;
import in.tekmaan.nagrik.persistence.entity.AuditEventEntity;
import in.tekmaan.nagrik.persistence.repository.AuditEventRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditEventRepository repository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public AuditEventEntity record(
            UUID sessionId,
            String actorId,
            String actorRole,
            String category,
            String action,
            String resourceType,
            String resourceId,
            Map<String, Object> details
    ) {
        AuditEventEntity entity = new AuditEventEntity();
        entity.setSessionId(sessionId);
        entity.setActorId(actorId);
        entity.setActorRole(actorRole != null ? actorRole : "SYSTEM");
        entity.setEventCategory(category);
        entity.setEventAction(action);
        entity.setResourceType(resourceType);
        entity.setResourceId(resourceId);
        try {
            entity.setDetailsJson(objectMapper.writeValueAsString(details != null ? details : Map.of()));
        } catch (Exception e) {
            entity.setDetailsJson("{}");
        }
        return repository.save(entity);
    }

    public List<AuditEventEntity> listRecent() {
        return repository.findTop100ByOrderByCreatedAtDesc();
    }

    public List<AuditEventEntity> listBySession(UUID sessionId) {
        return repository.findBySessionIdOrderByCreatedAtDesc(sessionId);
    }
}
