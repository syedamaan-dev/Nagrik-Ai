package in.tekmaan.nagrik.controller;

import in.tekmaan.nagrik.cases.CaseFileService;
import in.tekmaan.nagrik.conversation.ConversationService;
import in.tekmaan.nagrik.dto.ApiDtos;
import in.tekmaan.nagrik.discovery.SchemeDiscoveryResponse;
import in.tekmaan.nagrik.discovery.SchemeDiscoveryService;
import in.tekmaan.nagrik.exception.ResourceNotFoundException;
import in.tekmaan.nagrik.journey.ImpactEvaluationResult;
import in.tekmaan.nagrik.knowledge.KnowledgeService;
import in.tekmaan.nagrik.persistence.entity.*;
import in.tekmaan.nagrik.persistence.repository.*;
import in.tekmaan.nagrik.speech.SpeechProvider;
import in.tekmaan.nagrik.service.ServiceNavigationResponse;
import in.tekmaan.nagrik.service.ServiceNavigationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class CitizenController {

    private final ConversationService conversationService;
    private final ConversationMessageRepository messageRepo;
    private final CitizenFactRepository factRepo;
    private final FactEventRepository factEventRepo;
    private final WorkflowNodeRepository workflowRepo;
    private final ImpactEvaluationRepository impactRepo;
    private final ClarificationEventRepository clarificationRepo;
    private final CaseFileService caseFileService;
    private final KnowledgeService knowledgeService;
    private final SpeechProvider speechProvider;
    private final SchemeDiscoveryService schemeDiscoveryService;
    private final ServiceNavigationService serviceNavigationService;

    public CitizenController(
            ConversationService conversationService,
            ConversationMessageRepository messageRepo,
            CitizenFactRepository factRepo,
            FactEventRepository factEventRepo,
            WorkflowNodeRepository workflowRepo,
            ImpactEvaluationRepository impactRepo,
            ClarificationEventRepository clarificationRepo,
            CaseFileService caseFileService,
            KnowledgeService knowledgeService,
            SpeechProvider speechProvider,
            SchemeDiscoveryService schemeDiscoveryService,
            ServiceNavigationService serviceNavigationService
    ) {
        this.conversationService = conversationService;
        this.messageRepo = messageRepo;
        this.factRepo = factRepo;
        this.factEventRepo = factEventRepo;
        this.workflowRepo = workflowRepo;
        this.impactRepo = impactRepo;
        this.clarificationRepo = clarificationRepo;
        this.caseFileService = caseFileService;
        this.knowledgeService = knowledgeService;
        this.speechProvider = speechProvider;
        this.schemeDiscoveryService = schemeDiscoveryService;
        this.serviceNavigationService = serviceNavigationService;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionEntity createSession(@RequestBody(required = false) ApiDtos.CreateSessionRequest req) {
        String lang = req != null ? req.preferredLanguage() : "en-IN";
        String channel = req != null ? req.channel() : "WEB_VOICE";
        String name = req != null ? req.citizenDisplayName() : null;
        String packKey = req != null ? req.packKey() : null;
        Integer packVersion = req != null ? req.packVersion() : null;
        return conversationService.createSession(lang, channel, name, packKey, packVersion);
    }

    @PatchMapping("/sessions/{sessionId}/language")
    public SessionEntity updatePreferredLanguage(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ApiDtos.UpdatePreferredLanguageRequest req
    ) {
        return conversationService.updatePreferredLanguage(sessionId, req.preferredLanguage());
    }

    @GetMapping("/sessions/{sessionId}")
    public Map<String, Object> getSessionSnapshot(@PathVariable UUID sessionId) {
        SessionEntity session = conversationService.getSession(sessionId);
        Map<String, Object> snapshot = new java.util.LinkedHashMap<>();
        snapshot.put("session", session);
        snapshot.put("messages", messageRepo.findBySessionIdOrderByCreatedAtAsc(sessionId));
        snapshot.put("facts", factRepo.findBySessionIdOrderByFactKeyAsc(sessionId));
        snapshot.put("factEvents", factEventRepo.findBySessionIdOrderByCreatedAtAsc(sessionId));
        snapshot.put("workflowNodes", workflowRepo.findBySessionIdOrderBySequenceOrderAsc(sessionId));
        snapshot.put("latestImpact", impactRepo.findTopBySessionIdOrderByEvaluatedAtDesc(sessionId).orElse(null));
        snapshot.put("latestImpactEvaluation", conversationService.evaluateCurrentImpact(session));
        snapshot.put("openClarifications", clarificationRepo.findBySessionIdAndStatus(sessionId, "OPEN"));
        snapshot.put("caseFile", caseFileService.findBySession(sessionId).orElse(null));
        return snapshot;
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public List<ConversationMessageEntity> getMessages(@PathVariable UUID sessionId) {
        return messageRepo.findBySessionIdOrderByCreatedAtAsc(sessionId);
    }

    @PostMapping("/sessions/{sessionId}/turns/text")
    public Map<String, Object> submitTextTurn(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ApiDtos.TextTurnRequest req
    ) {
        return conversationService.processTextTurn(sessionId, req.text(), req.languageCode(), "TEXT", null);
    }

    @PostMapping(value = "/sessions/{sessionId}/turns/voice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> submitVoiceTurn(
            @PathVariable UUID sessionId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "languageCode", required = false) String languageCode,
            @RequestParam(value = "mode", defaultValue = "transcribe") String mode
    ) throws IOException {
        return conversationService.processVoiceTurn(
                sessionId,
                file.getBytes(),
                file.getOriginalFilename(),
                languageCode,
                mode
        );
    }

    @GetMapping("/sessions/{sessionId}/facts")
    public List<CitizenFactEntity> getFacts(@PathVariable UUID sessionId) {
        return factRepo.findBySessionIdOrderByFactKeyAsc(sessionId);
    }

    @GetMapping("/sessions/{sessionId}/scheme-discovery")
    public SchemeDiscoveryResponse discoverSchemes(@PathVariable UUID sessionId) {
        conversationService.getSession(sessionId);
        return schemeDiscoveryService.discover(sessionId);
    }

    @GetMapping("/sessions/{sessionId}/service-navigation")
    public ServiceNavigationResponse navigateServices(@PathVariable UUID sessionId) {
        conversationService.getSession(sessionId);
        return serviceNavigationService.navigate(sessionId);
    }

    @PatchMapping("/sessions/{sessionId}/facts/{factKey}")
    public CitizenFactEntity updateFact(
            @PathVariable UUID sessionId,
            @PathVariable String factKey,
            @Valid @RequestBody ApiDtos.UpdateFactRequest req
    ) {
        return conversationService.updateFact(sessionId, factKey, req.value(), req.state(), "CITIZEN", req.reason());
    }

    @PostMapping("/sessions/{sessionId}/evaluate-impact")
    public ImpactEvaluationResult evaluateImpact(@PathVariable UUID sessionId) {
        SessionEntity session = conversationService.getSession(sessionId);
        return conversationService.evaluateAndPersistImpact(session, "MANUAL_REEVALUATION");
    }

    @PostMapping("/sessions/{sessionId}/clarifications/answer")
    public Map<String, Object> answerClarification(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ApiDtos.ClarificationAnswerRequest req
    ) {
        return conversationService.answerClarification(
                sessionId, req.factKey(), req.answerValue(), req.reason()
        );
    }

    @GetMapping("/sessions/{sessionId}/case-file")
    public ServiceReadinessCaseEntity getCaseFile(@PathVariable UUID sessionId) {
        return caseFileService.findBySession(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Case file not generated yet for session: " + sessionId));
    }

    @PostMapping("/speech/synthesize")
    public SpeechProvider.SynthesisResult synthesizeSpeech(@Valid @RequestBody ApiDtos.TtsRequest req) {
        return speechProvider.synthesize(req.text(), req.languageCode());
    }

    @GetMapping("/service-packs")
    public List<ServicePackEntity> listVisibleServicePacks() {
        return knowledgeService.listVisiblePacks();
    }

    // ---- Canonical Phase 2 API routes ----

    @PostMapping("/text/turn")
    public Map<String, Object> submitTextTurnCanonical(
            @Valid @RequestBody ApiDtos.TextTurnWithSessionRequest req
    ) {
        return conversationService.processTextTurn(req.sessionId(), req.text(), req.languageCode(), "TEXT", null);
    }

    @PostMapping(value = "/voice/turn", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> submitVoiceTurnCanonical(
            @RequestParam("sessionId") UUID sessionId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "languageCode", required = false) String languageCode,
            @RequestParam(value = "mode", defaultValue = "transcribe") String mode
    ) throws IOException {
        return conversationService.processVoiceTurn(
                sessionId,
                file.getBytes(),
                file.getOriginalFilename(),
                languageCode,
                mode
        );
    }

    @PostMapping("/facts/{factId}/confirm")
    public CitizenFactEntity confirmFactById(
            @PathVariable UUID factId,
            @RequestBody(required = false) ApiDtos.ConfirmFactRequest req
    ) {
        String value = req != null ? req.value() : null;
        String reason = req != null ? req.reason() : null;
        return conversationService.confirmFactById(factId, value, reason);
    }

    @PostMapping("/facts/{factId}/correct")
    public CitizenFactEntity correctFactById(
            @PathVariable UUID factId,
            @Valid @RequestBody ApiDtos.CorrectFactRequest req
    ) {
        return conversationService.correctFactById(factId, req.value(), req.reason());
    }

    @PostMapping("/journeys/evaluate")
    public ImpactEvaluationResult evaluateJourney(
            @RequestBody ApiDtos.EvaluateJourneyRequest req
    ) {
        return conversationService.evaluateJourneySpec(req);
    }

    @PostMapping("/clarifications/{clarificationId}/answer")
    public Map<String, Object> answerClarificationById(
            @PathVariable UUID clarificationId,
            @Valid @RequestBody ApiDtos.ClarificationAnswerByIdRequest req
    ) {
        return conversationService.answerClarificationById(clarificationId, req.answerValue(), req.reason());
    }

    @GetMapping("/cases/{caseId}")
    public ServiceReadinessCaseEntity getCaseById(@PathVariable String caseId) {
        return caseFileService.findByIdOrReference(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Case not found: " + caseId));
    }
}
