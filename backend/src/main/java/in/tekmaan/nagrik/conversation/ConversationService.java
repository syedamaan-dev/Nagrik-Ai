package in.tekmaan.nagrik.conversation;

import tools.jackson.databind.ObjectMapper;
import in.tekmaan.nagrik.audit.AuditService;
import in.tekmaan.nagrik.cases.CaseFileService;
import in.tekmaan.nagrik.dto.ApiDtos;
import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.gemini.GeminiSemanticService;
import in.tekmaan.nagrik.journey.*;
import in.tekmaan.nagrik.knowledge.KnowledgeService;
import in.tekmaan.nagrik.persistence.entity.*;
import in.tekmaan.nagrik.persistence.repository.*;
import in.tekmaan.nagrik.safety.SafetyPolicy;
import in.tekmaan.nagrik.speech.SpeechProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class ConversationService {

    private final SessionRepository sessionRepo;
    private final ConversationMessageRepository messageRepo;
    private final CitizenFactRepository factRepo;
    private final FactEventRepository factEventRepo;
    private final WorkflowNodeRepository workflowRepo;
    private final ImpactEvaluationRepository impactRepo;
    private final ClarificationEventRepository clarificationRepo;
    private final ServicePackLoaderService packLoader;
    private final JourneyImpactGateEngine jigEngine;
    private final CriticalFactMapper criticalFactMapper;
    private final GeminiSemanticService geminiService;
    private final SpeechProvider speechProvider;
    private final KnowledgeService knowledgeService;
    private final CaseFileService caseFileService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final in.tekmaan.nagrik.config.NagrikProperties properties;

    public ConversationService(
            SessionRepository sessionRepo,
            ConversationMessageRepository messageRepo,
            CitizenFactRepository factRepo,
            FactEventRepository factEventRepo,
            WorkflowNodeRepository workflowRepo,
            ImpactEvaluationRepository impactRepo,
            ClarificationEventRepository clarificationRepo,
            ServicePackLoaderService packLoader,
            JourneyImpactGateEngine jigEngine,
            CriticalFactMapper criticalFactMapper,
            GeminiSemanticService geminiService,
            SpeechProvider speechProvider,
            KnowledgeService knowledgeService,
            CaseFileService caseFileService,
            AuditService auditService,
            ObjectMapper objectMapper,
            in.tekmaan.nagrik.config.NagrikProperties properties
    ) {
        this.sessionRepo = sessionRepo;
        this.messageRepo = messageRepo;
        this.factRepo = factRepo;
        this.factEventRepo = factEventRepo;
        this.workflowRepo = workflowRepo;
        this.impactRepo = impactRepo;
        this.clarificationRepo = clarificationRepo;
        this.packLoader = packLoader;
        this.jigEngine = jigEngine;
        this.criticalFactMapper = criticalFactMapper;
        this.geminiService = geminiService;
        this.speechProvider = speechProvider;
        this.knowledgeService = knowledgeService;
        this.caseFileService = caseFileService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Transactional
    public SessionEntity createSession(String preferredLanguage, String channel, String citizenName) {
        return createSession(preferredLanguage, channel, citizenName, null, null);
    }

    @Transactional
    public SessionEntity createSession(String preferredLanguage, String channel, String citizenName,
                                       String packKey, Integer packVersion) {
        String effectivePackKey = (packKey != null && !packKey.isBlank())
                ? packKey
                : (properties != null && properties.packs() != null ? properties.packs().defaultPackKey() : null);
        // Resolve strictly from PostgreSQL via ServicePackLoaderService (never silently falls back to SyntheticJourneyCatalog)
        ServicePackLoaderService.LoadedServicePack loaded = packLoader.resolveActivePack(effectivePackKey, packVersion, java.time.LocalDate.now());
        ServicePackEntity boundPack = loaded.entity();
        JourneySpecDefinition spec = loaded.spec();

        SessionEntity session = new SessionEntity();
        session.setSessionToken("sess_" + UUID.randomUUID().toString().replace("-", ""));
        session.setServicePackId(boundPack.getId());
        session.setServicePackVersion(boundPack.getVersion());
        session.setJourneyKey(spec.journeyKey());
        session.setPreferredLanguage(preferredLanguage != null && !preferredLanguage.isBlank() ? preferredLanguage : "en-IN");
        session.setChannel(channel != null && !channel.isBlank() ? channel : "WEB_VOICE");
        session.setCitizenDisplayName(citizenName);
        session.setStatus("ACTIVE");
        session = sessionRepo.save(session);

        // Initialize mapped critical & optional facts as UNOBSERVED
        for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
            CitizenFactEntity fact = new CitizenFactEntity();
            fact.setSessionId(session.getId());
            fact.setFactKey(def.factKey());
            fact.setLabel(def.label());
            fact.setValueType(def.valueType());
            fact.setState(FactState.UNOBSERVED);
            fact.setCritical(def.critical());
            fact.setSourceReference(def.sourceReference());
            fact.setCandidateValuesJson(toJson(def.allowedValues()));
            fact.setUpdatedBy("SYSTEM");
            factRepo.save(fact);
        }

        // Initialize workflow nodes
        for (JourneySpecDefinition.WorkflowNodeDefinition nd : spec.workflowNodes()) {
            WorkflowNodeEntity node = new WorkflowNodeEntity();
            node.setSessionId(session.getId());
            node.setNodeKey(nd.nodeKey());
            node.setTitle(nd.title());
            node.setDescription(nd.description());
            node.setSequenceOrder(nd.sequenceOrder());
            node.setDependsOnFactsCsv(String.join(",", nd.dependsOnFacts()));
            node.setCanProceedIndependently(nd.canProceedIndependently());
            node.setStatus(nd.canProceedIndependently() ? "READY" : "PENDING");
            workflowRepo.save(node);
        }

        // Welcome message
        ConversationMessageEntity welcome = new ConversationMessageEntity();
        welcome.setSessionId(session.getId());
        welcome.setSender("ASSISTANT");
        welcome.setModality("TEXT");
        welcome.setLanguageCode(session.getPreferredLanguage());
        welcome.setContent("Namaste! I am NAGRIK, your decision-safe service preparation assistant. Tell me by voice or text which certificate you are preparing for. Before locking any checklist, I will check whether any missing detail changes the outcome.");
        messageRepo.save(welcome);

        auditService.record(session.getId(), "CITIZEN", "CITIZEN", "SESSION", "CREATED", "SESSION", session.getId().toString(),
                Map.of("language", session.getPreferredLanguage(), "channel", session.getChannel()));

        evaluateAndPersistImpact(session, "SESSION_INITIALIZED");
        return session;
    }

    public SessionEntity getSession(UUID sessionId) {
        return sessionRepo.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found: " + sessionId));
    }

    @Transactional
    public Map<String, Object> processTextTurn(UUID sessionId, String text, String languageCode, String modality, String sttProvider) {
        SessionEntity session = getSession(sessionId);

        ConversationMessageEntity userMsg = new ConversationMessageEntity();
        userMsg.setSessionId(sessionId);
        userMsg.setSender("CITIZEN");
        userMsg.setModality(modality != null ? modality : "TEXT");
        userMsg.setContent(text);
        userMsg.setOriginalTranscript("VOICE".equalsIgnoreCase(modality) ? text : null);
        userMsg.setLanguageCode(languageCode != null ? languageCode : session.getPreferredLanguage());
        userMsg.setSttProvider(sttProvider);
        messageRepo.save(userMsg);

        // Safety refusal check first
        if (SafetyPolicy.containsUnsupportedRequest(text)) {
            ConversationMessageEntity refusal = saveAssistantMessage(sessionId, SafetyPolicy.unsupportedRefusalMessage(), session.getPreferredLanguage(), List.of());
            auditService.record(sessionId, "CITIZEN", "CITIZEN", "SAFETY", "UNSUPPORTED_REQUEST_REFUSED", "SESSION", sessionId.toString(),
                    Map.of("snippet", text.length() > 120 ? text.substring(0, 120) : text));
            return Map.of(
                    "assistantMessage", refusal,
                    "safetyRefusal", true,
                    "impactEvaluation", runEvaluationResponse(session, "SAFETY_REFUSAL")
            );
        }

        // Bounded, service-pack-aware semantic extraction (NEVER marks CONFIRMED)
        JourneySpecDefinition activeSpec = loadSessionSpec(session);
        GeminiSemanticService.ExtractionResponse extraction = geminiService.extractCandidateFacts(text, activeSpec);
        for (GeminiSemanticService.ExtractedFact ef : extraction.facts()) {
            applyExtractedFact(sessionId, ef);
        }

        // Grounded RAG citations
        List<SourceChunkEntity> chunks = knowledgeService.retrieveRelevantChunks(session.getServicePackId(), text);
        List<Map<String, String>> citations = chunks.stream()
                .map(c -> Map.of("sectionRef", c.getSectionRef() != null ? c.getSectionRef() : "REF", "excerpt", c.getContent()))
                .toList();

        // Deterministic JIG evaluation
        ImpactEvaluationResult eval = evaluateAndPersistImpact(session, "CITIZEN_TURN");

        // Build response strictly aligned with JIG outcome
        StringBuilder reply = new StringBuilder();
        if (!extraction.facts().isEmpty()) {
            reply.append("I noted candidate detail(s) from your message. Please confirm them in the Facts panel — I will never silently assume unconfirmed critical facts.\n\n");
        }
        if (eval.minimumClarification() != null) {
            reply.append(eval.minimumClarification().questionText())
                    .append("\nWhy this matters: ").append(eval.minimumClarification().impactSummary());
        } else if (eval.decisionStatus() == ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED) {
            reply.append(eval.explanation());
        } else {
            reply.append("All critical facts are confirmed with no outcome divergence. Your service-readiness checklist and mock summary are ready for review.");
        }

        ConversationMessageEntity assistantMsg = saveAssistantMessage(sessionId, reply.toString(), session.getPreferredLanguage(), citations);
        return Map.of(
                "assistantMessage", assistantMsg,
                "extractionProvider", extraction.provider(),
                "extractionNotice", extraction.notice() != null ? extraction.notice() : "",
                "citations", citations,
                "impactEvaluation", eval,
                "safetyRefusal", false
        );
    }

    @Transactional
    public Map<String, Object> processVoiceTurn(UUID sessionId, byte[] audioBytes, String fileName, String languageCode, String mode) {
        SessionEntity session = getSession(sessionId);
        SpeechProvider.TranscriptionResult stt = speechProvider.transcribe(audioBytes, fileName,
                languageCode != null ? languageCode : session.getPreferredLanguage(), mode);

        if (!stt.liveProviderUsed() || stt.transcript() == null || stt.transcript().isBlank()) {
            return Map.of(
                    "liveProviderUsed", false,
                    "provider", stt.provider(),
                    "model", stt.model(),
                    "transcript", "",
                    "notice", stt.notice() != null ? stt.notice() : "No transcript returned. Please repeat or type your message."
            );
        }

        Map<String, Object> turnResult = new LinkedHashMap<>(
                processTextTurn(sessionId, stt.transcript(), stt.languageCode(), "VOICE", stt.provider())
        );
        turnResult.put("liveProviderUsed", true);
        turnResult.put("sttProvider", stt.provider());
        turnResult.put("sttModel", stt.model());
        turnResult.put("transcript", stt.transcript());
        return turnResult;
    }

    @Transactional
    public CitizenFactEntity updateFact(UUID sessionId, String factKey, String value, FactState newState, String actor, String reason) {
        SessionEntity session = getSession(sessionId);
        CitizenFactEntity fact = factRepo.findBySessionIdAndFactKey(sessionId, factKey)
                .orElseThrow(() -> new ResourceNotFoundException("Fact not found: " + factKey));

        FactState targetState = newState != null ? newState : FactState.CONFIRMED;
        if (!criticalFactMapper.isTransitionAllowed(fact.getState(), targetState)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_FACT_TRANSITION",
                    "Cannot transition fact '" + factKey + "' from " + fact.getState() + " to " + targetState);
        }

        // Validate value against active session-bound service pack when confirming
        JourneySpecDefinition spec = loadSessionSpec(session);
        if (targetState == FactState.CONFIRMED) {
            JourneySpecDefinition.FactDefinition def = criticalFactMapper.findFactDefinition(spec, factKey).orElse(null);
            if (def != null) {
                CriticalFactMapper.ValidationResult vr = criticalFactMapper.validateFactValue(def, value);
                if (!vr.valid()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE", vr.reason());
                }
            }
        }

        String prevState = fact.getState().name();
        String prevVal = fact.getFactValue();

        fact.setFactValue(value);
        fact.setState(targetState);
        fact.setUpdatedBy(actor != null ? actor : "CITIZEN");
        fact.setNotes(reason);
        fact.setUpdatedAt(Instant.now());
        fact = factRepo.save(fact);

        // Append-only fact event log (corrections always create new events, never overwrite history)
        FactEventEntity evt = new FactEventEntity();
        evt.setSessionId(sessionId);
        evt.setFactKey(factKey);
        evt.setEventType(resolveEventType(fact.getState(), prevVal, value));
        evt.setPreviousState(prevState);
        evt.setNewState(fact.getState().name());
        evt.setPreviousValue(prevVal);
        evt.setNewValue(value);
        evt.setActor(fact.getUpdatedBy());
        evt.setReason(reason != null ? reason : "Manual citizen update");
        factEventRepo.save(evt);

        // Close open clarification events for this fact if confirmed
        if (fact.getState() == FactState.CONFIRMED || fact.getState() == FactState.NOT_APPLICABLE) {
            for (ClarificationEventEntity ce : clarificationRepo.findBySessionIdAndStatus(sessionId, "OPEN")) {
                if (ce.getFactKey().equals(factKey)) {
                    ce.setStatus("ANSWERED");
                    ce.setCitizenResponse(value);
                    ce.setAnsweredAt(Instant.now());
                    clarificationRepo.save(ce);
                }
            }
        }

        auditService.record(sessionId, fact.getUpdatedBy(), "CITIZEN", "FACT", "FACT_" + fact.getState().name(),
                "CITIZEN_FACT", factKey, Map.of("previousValue", prevVal != null ? prevVal : "", "newValue", value != null ? value : ""));

        evaluateAndPersistImpact(session, "FACT_UPDATED:" + factKey);
        return fact;
    }

    @Transactional
    public CitizenFactEntity confirmFactById(UUID factId, String value, String reason) {
        CitizenFactEntity fact = factRepo.findById(factId)
                .orElseThrow(() -> new ResourceNotFoundException("Fact not found: " + factId));
        String resolvedValue = (value != null && !value.isBlank()) ? value : fact.getFactValue();
        return updateFact(
                fact.getSessionId(),
                fact.getFactKey(),
                resolvedValue,
                FactState.CONFIRMED,
                "CITIZEN",
                reason != null ? reason : "Fact confirmed by citizen"
        );
    }

    @Transactional
    public CitizenFactEntity correctFactById(UUID factId, String newValue, String reason) {
        CitizenFactEntity fact = factRepo.findById(factId)
                .orElseThrow(() -> new ResourceNotFoundException("Fact not found: " + factId));
        return updateFact(
                fact.getSessionId(),
                fact.getFactKey(),
                newValue,
                FactState.CONFIRMED,
                "CITIZEN",
                reason != null ? reason : "Fact corrected by citizen"
        );
    }

    @Transactional
    public Map<String, Object> answerClarificationById(UUID clarificationId, String answerValue, String reason) {
        ClarificationEventEntity ce = clarificationRepo.findById(clarificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Clarification not found: " + clarificationId));
        CitizenFactEntity updated = updateFact(
                ce.getSessionId(),
                ce.getFactKey(),
                answerValue,
                FactState.CONFIRMED,
                "CITIZEN",
                reason != null ? reason : "Answered clarification " + clarificationId
        );
        SessionEntity session = getSession(ce.getSessionId());
        ImpactEvaluationResult eval = runEvaluationResponse(session, "CLARIFICATION_ANSWERED:" + clarificationId);
        return Map.of(
                "clarificationId", clarificationId,
                "updatedFact", updated,
                "impactEvaluation", eval
        );
    }

    @Transactional
    public ImpactEvaluationResult evaluateJourneySpec(ApiDtos.EvaluateJourneyRequest req) {
        if (req.sessionId() != null && (req.facts() == null || req.facts().isEmpty())) {
            SessionEntity session = getSession(req.sessionId());
            return evaluateAndPersistImpact(session, "JOURNEY_EVALUATE_API");
        }
        ServicePackLoaderService.LoadedServicePack loaded = packLoader.resolveActivePack(
                req.journeyKey(), null, java.time.LocalDate.now());
        JourneySpecDefinition spec = loaded.spec();

        Map<String, JourneyImpactGateEngine.FactSnapshot> snapshots = new LinkedHashMap<>();
        if (req.facts() != null) {
            for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
                ApiDtos.CandidateFactInput input = req.facts().get(def.factKey());
                if (input != null) {
                    snapshots.put(def.factKey(), new JourneyImpactGateEngine.FactSnapshot(
                            def.factKey(),
                            def.label(),
                            input.state() != null ? input.state() : FactState.CANDIDATE,
                            input.value(),
                            input.candidateValues() != null ? input.candidateValues() : List.of(),
                            def.critical()
                    ));
                }
            }
        }
        return jigEngine.evaluate(spec, snapshots);
    }

    private String resolveEventType(FactState newState, String prevVal, String newVal) {
        return switch (newState) {
            case CONFIRMED -> (prevVal != null && !prevVal.equals(newVal)) ? "CORRECTED" : "CONFIRMED";
            case CONFLICTING -> "CONFLICT_DETECTED";
            case UNCERTAIN -> "MARKED_UNCERTAIN";
            case NOT_APPLICABLE -> "MARKED_NOT_APPLICABLE";
            case UNSUPPORTED -> "MARKED_UNSUPPORTED";
            default -> "UPDATED";
        };
    }

    @Transactional
    public ImpactEvaluationResult evaluateAndPersistImpact(SessionEntity session, String triggerReason) {
        JourneySpecDefinition spec = loadSessionSpec(session);
        List<CitizenFactEntity> facts = factRepo.findBySessionIdOrderByFactKeyAsc(session.getId());
        Map<String, JourneyImpactGateEngine.FactSnapshot> snapshots = new LinkedHashMap<>();

        for (CitizenFactEntity f : facts) {
            snapshots.put(f.getFactKey(), new JourneyImpactGateEngine.FactSnapshot(
                    f.getFactKey(),
                    f.getLabel(),
                    f.getState(),
                    f.getFactValue(),
                    fromJsonList(f.getCandidateValuesJson()),
                    f.isCritical()
            ));
        }

        ImpactEvaluationResult eval = jigEngine.evaluate(spec, snapshots);

        ImpactEvaluationEntity record = new ImpactEvaluationEntity();
        record.setSessionId(session.getId());
        record.setTriggerReason(triggerReason);
        record.setDecisionStatus(eval.decisionStatus().name());
        record.setMaterialDivergenceDetected(eval.materialDivergenceDetected());
        record.setAffectedFactsCsv(String.join(",", eval.affectedFactKeys()));
        record.setHeldNodesCsv(String.join(",", eval.heldNodeKeys()));
        record.setRunnableNodesCsv(String.join(",", eval.runnableNodeKeys()));
        record.setScenariosJson(toJson(eval.scenarios()));
        record.setExplanation(eval.explanation());
        record = impactRepo.save(record);

        // Apply selective workflow containment to persisted nodes
        for (WorkflowNodeEntity node : workflowRepo.findBySessionIdOrderBySequenceOrderAsc(session.getId())) {
            if (eval.heldNodeKeys().contains(node.getNodeKey())) {
                node.setStatus(eval.decisionStatus() == ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED ? "STOPPED" : "HELD");
                node.setHoldReason(eval.nodeHoldReasons().get(node.getNodeKey()));
            } else {
                node.setStatus("READY");
                node.setHoldReason(null);
            }
            node.setUpdatedAt(Instant.now());
            workflowRepo.save(node);
        }

        // Persist open clarification if needed
        if (eval.minimumClarification() != null) {
            String key = eval.minimumClarification().factKey();
            boolean alreadyOpen = clarificationRepo.findBySessionIdAndStatus(session.getId(), "OPEN")
                    .stream().anyMatch(c -> c.getFactKey().equals(key));
            if (!alreadyOpen) {
                ClarificationEventEntity ce = new ClarificationEventEntity();
                ce.setSessionId(session.getId());
                ce.setImpactEvaluationId(record.getId());
                ce.setFactKey(key);
                ce.setQuestionText(eval.minimumClarification().questionText());
                ce.setOptionsJson(toJson(eval.minimumClarification().options()));
                ce.setImpactSummary(eval.minimumClarification().impactSummary());
                ce.setStatus("OPEN");
                clarificationRepo.save(ce);
            }
        }

        session.setCurrentPathway(eval.resolvedSignature().pathway());
        session.setStatus(switch (eval.decisionStatus()) {
            case SAFE_TO_PROCEED -> "READY_FOR_REVIEW";
            case STOPPED_AND_REFERRED -> "REFERRED";
            case CONTAINED_WITH_PARTIAL_PROGRESS -> "CONTAINED";
            case CLARIFICATION_REQUIRED -> "AWAITING_CLARIFICATION";
        });
        session.setUpdatedAt(Instant.now());
        sessionRepo.save(session);

        // Keep case file synchronized
        caseFileService.generateOrUpdate(session, eval);

        auditService.record(session.getId(), "JIG_ENGINE", "SYSTEM", "JIG", "EVALUATED",
                "IMPACT_EVALUATION", record.getId().toString(),
                Map.of("decisionStatus", eval.decisionStatus().name(), "divergence", eval.materialDivergenceDetected()));

        return eval;
    }

    public ImpactEvaluationResult runEvaluationResponse(SessionEntity session, String reason) {
        return evaluateAndPersistImpact(session, reason);
    }

    private JourneySpecDefinition loadSessionSpec(SessionEntity session) {
        if (session.getServicePackId() != null) {
            return packLoader.loadById(session.getServicePackId(), java.time.LocalDate.now()).spec();
        }
        return packLoader.resolveActivePack(session.getJourneyKey(), session.getServicePackVersion(),
                java.time.LocalDate.now()).spec();
    }

    private void applyExtractedFact(UUID sessionId, GeminiSemanticService.ExtractedFact ef) {
        Optional<CitizenFactEntity> opt = factRepo.findBySessionIdAndFactKey(sessionId, ef.factKey());
        if (opt.isEmpty()) {
            return;
        }
        CitizenFactEntity fact = opt.get();
        // Never silently overwrite a citizen-CONFIRMED fact with an LLM extraction
        if (fact.getState() == FactState.CONFIRMED && ef.proposedValue() != null && !ef.proposedValue().equalsIgnoreCase(fact.getFactValue())) {
            String prevState = fact.getState().name();
            fact.setState(FactState.CONFLICTING);
            fact.setNotes("Conflict detected with new statement: " + ef.proposedValue());
            factRepo.save(fact);
            logFactEvent(sessionId, ef.factKey(), "CONFLICT_DETECTED", prevState, "CONFLICTING", fact.getFactValue(), ef.proposedValue(), "EXTRACTOR", ef.reason());
            return;
        }
        if (fact.getState() == FactState.UNOBSERVED || fact.getState() == FactState.CANDIDATE) {
            String prevState = fact.getState().name();
            String prevVal = fact.getFactValue();
            if (ef.proposedValue() != null) {
                fact.setFactValue(ef.proposedValue());
            }
            fact.setState(ef.proposedState() == FactState.CONFIRMED ? FactState.CANDIDATE : ef.proposedState());
            fact.setUpdatedBy("EXTRACTOR");
            fact.setNotes(ef.reason());
            fact.setUpdatedAt(Instant.now());
            factRepo.save(fact);
            logFactEvent(sessionId, ef.factKey(), "EXTRACTED", prevState, fact.getState().name(), prevVal, ef.proposedValue(), "EXTRACTOR", ef.reason());
        }
    }

    private void logFactEvent(UUID sessionId, String factKey, String eventType, String prevState, String newState, String prevVal, String newVal, String actor, String reason) {
        FactEventEntity evt = new FactEventEntity();
        evt.setSessionId(sessionId);
        evt.setFactKey(factKey);
        evt.setEventType(eventType);
        evt.setPreviousState(prevState);
        evt.setNewState(newState);
        evt.setPreviousValue(prevVal);
        evt.setNewValue(newVal);
        evt.setActor(actor);
        evt.setReason(reason);
        factEventRepo.save(evt);
    }

    private ConversationMessageEntity saveAssistantMessage(UUID sessionId, String content, String lang, List<Map<String, String>> citations) {
        ConversationMessageEntity msg = new ConversationMessageEntity();
        msg.setSessionId(sessionId);
        msg.setSender("ASSISTANT");
        msg.setModality("TEXT");
        msg.setLanguageCode(lang);
        msg.setContent(content);
        msg.setCitationsJson(toJson(citations));
        return messageRepo.save(msg);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (Exception e) {
            return List.of();
        }
    }
}
