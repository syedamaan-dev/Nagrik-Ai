package in.tekmaan.nagrik.controller;

import in.tekmaan.nagrik.audit.AuditService;
import in.tekmaan.nagrik.dto.ApiDtos;
import in.tekmaan.nagrik.knowledge.KnowledgeService;
import in.tekmaan.nagrik.persistence.entity.*;
import in.tekmaan.nagrik.persistence.repository.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Administrative REST endpoints. Protected by ROLE_ADMIN in SecurityConfig.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final KnowledgeService knowledgeService;
    private final ServicePackRepository packRepo;
    private final SessionRepository sessionRepo;
    private final ServiceReadinessCaseRepository caseRepo;
    private final AuditService auditService;

    public AdminController(
            KnowledgeService knowledgeService,
            ServicePackRepository packRepo,
            SessionRepository sessionRepo,
            ServiceReadinessCaseRepository caseRepo,
            AuditService auditService
    ) {
        this.knowledgeService = knowledgeService;
        this.packRepo = packRepo;
        this.sessionRepo = sessionRepo;
        this.caseRepo = caseRepo;
        this.auditService = auditService;
    }

    @GetMapping("/service-packs")
    public List<ServicePackEntity> listAllPacks() {
        return knowledgeService.listAllPacks();
    }

    @PostMapping("/service-packs")
    @ResponseStatus(HttpStatus.CREATED)
    public ServicePackEntity createPack(@Valid @RequestBody ApiDtos.CreateServicePackRequest req) {
        ServicePackEntity pack = new ServicePackEntity();
        pack.setPackKey(req.packKey());
        pack.setVersion(req.version());
        pack.setName(req.name());
        pack.setDescription(req.description());
        pack.setServiceCategory(req.serviceCategory());
        pack.setSynthetic(req.synthetic());
        pack.setApprovalStatus(req.approvalStatus() != null ? req.approvalStatus() : "DRAFT");
        pack.setSourceAuthority(req.sourceAuthority());
        pack.setUpdatedAt(Instant.now());
        ServicePackEntity saved = packRepo.save(pack);
        auditService.record(null, "ADMIN", "ADMIN", "ADMIN", "SERVICE_PACK_CREATED",
                "SERVICE_PACK", saved.getId().toString(), Map.of("packKey", saved.getPackKey(), "version", saved.getVersion()));
        return saved;
    }

    @GetMapping("/sessions")
    public List<SessionEntity> listAllSessions() {
        return sessionRepo.findAll();
    }

    @GetMapping("/cases")
    public List<ServiceReadinessCaseEntity> listAllCases() {
        return caseRepo.findAll();
    }

    @GetMapping("/audit-events")
    public List<AuditEventEntity> listAuditEvents() {
        return auditService.listRecent();
    }
}
