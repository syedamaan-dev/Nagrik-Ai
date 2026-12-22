package in.tekmaan.nagrik.cases;

import tools.jackson.databind.ObjectMapper;
import in.tekmaan.nagrik.audit.AuditService;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.journey.ImpactEvaluationResult;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import in.tekmaan.nagrik.persistence.entity.ServiceReadinessCaseEntity;
import in.tekmaan.nagrik.persistence.entity.SessionEntity;
import in.tekmaan.nagrik.persistence.repository.CitizenFactRepository;
import in.tekmaan.nagrik.persistence.repository.ServiceReadinessCaseRepository;
import in.tekmaan.nagrik.safety.SafetyPolicy;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Service
public class CaseFileService {

    private final ServiceReadinessCaseRepository caseRepo;
    private final CitizenFactRepository factRepo;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public CaseFileService(
            ServiceReadinessCaseRepository caseRepo,
            CitizenFactRepository factRepo,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.caseRepo = caseRepo;
        this.factRepo = factRepo;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    public ServiceReadinessCaseEntity generateOrUpdate(
            SessionEntity session,
            ImpactEvaluationResult eval
    ) {
        List<CitizenFactEntity> allFacts = factRepo.findBySessionIdOrderByFactKeyAsc(session.getId());
        List<Map<String, Object>> confirmed = new ArrayList<>();
        List<Map<String, Object>> unresolved = new ArrayList<>();

        for (CitizenFactEntity f : allFacts) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("factKey", f.getFactKey());
            item.put("label", f.getLabel());
            item.put("value", f.getFactValue());
            item.put("state", f.getState().name());
            item.put("critical", f.isCritical());
            item.put("sourceReference", f.getSourceReference());
            if (f.getState() == FactState.CONFIRMED || f.getState() == FactState.NOT_APPLICABLE) {
                confirmed.add(item);
            } else {
                unresolved.add(item);
            }
        }

        String readinessStatus = switch (eval.decisionStatus()) {
            case SAFE_TO_PROCEED -> "READY_FOR_CITIZEN_REVIEW";
            case STOPPED_AND_REFERRED -> "REFERRED_TO_HUMAN";
            default -> "PARTIAL";
        };

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("packKey", eval.packKey());
        payload.put("packVersion", eval.packVersion());
        payload.put("syntheticPack", eval.syntheticPack());
        payload.put("pathway", eval.resolvedSignature().pathway());
        payload.put("confirmedFacts", confirmed);
        payload.put("unresolvedFacts", unresolved);
        payload.put("requiredInformation", eval.resolvedSignature().requiredInformation());
        payload.put("documentChecklist", eval.resolvedSignature().documentChecklist());
        payload.put("evaluatedDocuments", eval.resolvedSignature().evaluatedDocuments());
        payload.put("citations", eval.citations());
        payload.put("containedRuleKeys", eval.containedRuleKeys());
        payload.put("mockApplicationSummary", eval.resolvedSignature().mockApplicationFields());
        payload.put("missingInformation", eval.affectedFactKeys());
        payload.put("nextPermittedAction", eval.resolvedSignature().nextPermittedAction());
        payload.put("syntheticFixtureNotice", eval.syntheticPack()
                ? "DEVELOPMENT ONLY: Generated using a synthetic fixture, NOT official government requirements."
                : "");
        payload.put("generatedAt", Instant.now().toString());

        ServiceReadinessCaseEntity entity = caseRepo.findBySessionId(session.getId())
                .orElseGet(() -> {
                    ServiceReadinessCaseEntity c = new ServiceReadinessCaseEntity();
                    c.setSessionId(session.getId());
                    c.setCaseReference("NGR-" + session.getId().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                    return c;
                });

        entity.setReadinessStatus(readinessStatus);
        entity.setPathway(eval.resolvedSignature().pathway());
        entity.setSafetyDisclaimer(SafetyPolicy.STANDARD_DISCLAIMER);
        if (eval.decisionStatus() == ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED) {
            entity.setReferralNote("Human referral recommended: " + eval.citizenExplanation());
        }
        try {
            entity.setCasePayloadJson(objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            entity.setCasePayloadJson("{}");
        }
        entity.setUpdatedAt(Instant.now());
        ServiceReadinessCaseEntity saved = caseRepo.save(entity);

        auditService.record(
                session.getId(),
                "SYSTEM",
                "SYSTEM",
                "CASE_FILE",
                "CASE_GENERATED",
                "SERVICE_READINESS_CASE",
                saved.getCaseReference(),
                Map.of("readinessStatus", readinessStatus, "pathway", saved.getPathway())
        );

        return saved;
    }

    public Optional<ServiceReadinessCaseEntity> findBySession(UUID sessionId) {
        return caseRepo.findBySessionId(sessionId);
    }

    public Optional<ServiceReadinessCaseEntity> findById(UUID caseId) {
        return caseRepo.findById(caseId);
    }

    public Optional<ServiceReadinessCaseEntity> findByIdOrReference(String caseIdOrRef) {
        if (caseIdOrRef == null || caseIdOrRef.isBlank()) {
            return Optional.empty();
        }
        try {
            UUID id = UUID.fromString(caseIdOrRef);
            Optional<ServiceReadinessCaseEntity> byId = caseRepo.findById(id);
            if (byId.isPresent()) {
                return byId;
            }
        } catch (IllegalArgumentException ignored) {
            // Fall through to caseReference lookup
        }
        return caseRepo.findByCaseReference(caseIdOrRef);
    }
}
