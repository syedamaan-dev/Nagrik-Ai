package in.tekmaan.nagrik.conversation;

import tools.jackson.databind.ObjectMapper;
import in.tekmaan.nagrik.audit.AuditService;
import in.tekmaan.nagrik.cases.CaseFileService;
import in.tekmaan.nagrik.dto.ApiDtos;
import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.ConversationFactCatalog;
import in.tekmaan.nagrik.gemini.GeminiSemanticService;
import in.tekmaan.nagrik.journey.*;
import in.tekmaan.nagrik.knowledge.KnowledgeService;
import in.tekmaan.nagrik.persistence.entity.*;
import in.tekmaan.nagrik.persistence.repository.*;
import in.tekmaan.nagrik.safety.SafetyPolicy;
import in.tekmaan.nagrik.speech.SpeechProvider;
import in.tekmaan.nagrik.translation.SarvamTranslationService;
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
    private final SarvamTranslationService translationService;
    private final CitizenIntentClassifier intentClassifier;
    private final ClarificationPlanner clarificationPlanner;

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
            in.tekmaan.nagrik.config.NagrikProperties properties,
            SarvamTranslationService translationService,
            CitizenIntentClassifier intentClassifier,
            ClarificationPlanner clarificationPlanner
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
        this.translationService = translationService;
        this.intentClassifier = intentClassifier;
        this.clarificationPlanner = clarificationPlanner;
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
        session.setPreferredLanguage(normalizeSupportedLanguage(preferredLanguage));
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
        for (JourneySpecDefinition.FactDefinition def : ConversationFactCatalog.forSpec(spec)) {
            CitizenFactEntity fact = new CitizenFactEntity();
            fact.setSessionId(session.getId());
            fact.setFactKey(def.factKey());
            fact.setLabel(def.label());
            fact.setValueType(def.valueType());
            fact.setState(FactState.UNOBSERVED);
            fact.setCritical(false);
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
        String welcomeEnglish = "Namaste! I am NAGRIK, your decision-safe service preparation assistant. Tell me by voice or text which certificate you are preparing for. Before locking any checklist, I will check whether any missing detail changes the outcome.";
        welcome.setContent(localizedWelcome(session.getPreferredLanguage(), welcomeEnglish));
        if (!"en-IN".equals(session.getPreferredLanguage())) {
            welcome.setOriginalContent(welcomeEnglish);
            welcome.setTranslationStatus("LOCALIZED");
        }
        messageRepo.save(welcome);

        auditService.record(session.getId(), "CITIZEN", "CITIZEN", "SESSION", "CREATED", "SESSION", session.getId().toString(),
                Map.of("language", session.getPreferredLanguage(), "channel", session.getChannel()));

        ImpactEvaluationResult initialEvaluation = evaluateAndPersistImpact(session, "SESSION_INITIALIZED");
        if (initialEvaluation.minimumClarification() != null) {
            String initialQuestion = initialEvaluation.minimumClarification().questionText()
                    + "\nWhy this matters: " + initialEvaluation.minimumClarification().impactSummary();
            saveAssistantMessage(session.getId(), initialQuestion, session.getPreferredLanguage(), List.of());
        }
        return session;
    }

    @Transactional
    public SessionEntity updatePreferredLanguage(UUID sessionId, String preferredLanguage) {
        SessionEntity session = getSession(sessionId);
        String language = normalizeSupportedLanguage(preferredLanguage);
        session.setPreferredLanguage(language);
        session.setUpdatedAt(Instant.now());
        session = sessionRepo.save(session);
        auditService.record(sessionId, "CITIZEN", "CITIZEN", "SESSION", "LANGUAGE_CHANGED",
                "SESSION", sessionId.toString(), Map.of("language", language));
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
        CitizenIntentClassification intent = intentClassifier.classify(text);
        applyIntentClassification(sessionId, intent);
        JourneySpecDefinition extractionSpec = ConversationFactCatalog.withSupplementalFacts(activeSpec);
        GeminiSemanticService.ExtractionResponse deterministic =
                geminiService.extractDeterministicCandidateFacts(text, extractionSpec);
        GeminiSemanticService.ExtractionResponse extraction = shouldUseDeterministicFastPath(text, deterministic)
                ? deterministic
                : geminiService.extractCandidateFacts(text, extractionSpec);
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
        ClarificationPlan clarificationPlan = clarificationPlanner.plan(
                intent,
                factRepo.findBySessionIdOrderByFactKeyAsc(sessionId)
        );
        if (clarificationPlan != null) {
            ensureClarification(session, clarificationPlan);
        }
        if (clarificationPlan == null && !intent.isScholarshipIntent()) {
            closeOpenClarifications(sessionId);
        }

        StringBuilder reply = buildCitizenReply(
                activeSpec, eval, extraction.facts(), intent, clarificationPlan);

        ConversationMessageEntity assistantMsg = saveAssistantMessage(sessionId, reply.toString(), session.getPreferredLanguage(), citations);
        return Map.of(
                "assistantMessage", assistantMsg,
                "extractionProvider", extraction.provider(),
                "extractionNotice", extraction.notice() != null ? extraction.notice() : "",
                "citations", citations,
                "impactEvaluation", eval,
                "intentClassification", intent,
                "clarificationPlan", clarificationPlan != null ? clarificationPlan : Map.of(),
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
        CitizenFactEntity updated = updateFactWithoutEvaluation(
                session, factKey, value, newState, actor, reason
        );
        evaluateAndPersistImpact(session, "FACT_UPDATED:" + factKey);
        return updated;
    }

    private CitizenFactEntity updateFactWithoutEvaluation(
            SessionEntity session,
            String factKey,
            String value,
            FactState newState,
            String actor,
            String reason
    ) {
        UUID sessionId = session.getId();
        CitizenFactEntity fact = factRepo.findBySessionIdAndFactKey(sessionId, factKey)
                .orElseThrow(() -> new ResourceNotFoundException("Fact not found: " + factKey));

        FactState targetState = newState != null ? newState : FactState.CONFIRMED;
        if (!criticalFactMapper.isTransitionAllowed(fact.getState(), targetState)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_FACT_TRANSITION",
                    "Cannot transition fact '" + factKey + "' from " + fact.getState() + " to " + targetState);
        }

        // Validate value against active session-bound service pack when confirming
        JourneySpecDefinition spec = loadSessionSpec(session);
        String normalizedValue = value;
        if (targetState == FactState.CONFIRMED) {
            if (ConversationFactCatalog.REPORTED_INCOME_AMOUNT.equals(factKey)) {
                normalizedValue = normalizeReportedIncomeAmount(value);
            } else if (ConversationFactCatalog.REPORTED_INCOME_PERIOD.equals(factKey)) {
                normalizedValue = normalizeReportedIncomePeriod(value);
            } else {
                JourneySpecDefinition.FactDefinition def = criticalFactMapper.findFactDefinition(spec, factKey).orElse(null);
                if (def != null) {
                    CriticalFactMapper.ValidationResult vr = criticalFactMapper.validateFactValue(def, value);
                    if (!vr.valid()) {
                        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE", vr.reason());
                    }
                } else {
                    JourneySpecDefinition.FactDefinition genericDef =
                            ConversationFactCatalog.findGenericFactDefinition(factKey);
                    if (genericDef != null) {
                        CriticalFactMapper.ValidationResult vr =
                                criticalFactMapper.validateFactValue(genericDef, value);
                        if (!vr.valid()) {
                            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE", vr.reason());
                        }
                    }
                }
            }
        }

        String prevState = fact.getState().name();
        String prevVal = fact.getFactValue();

        fact.setFactValue(normalizedValue);
        fact.setState(targetState);
        fact.setUpdatedBy(actor != null ? actor : "CITIZEN");
        fact.setNotes(reason);
        fact.setUpdatedAt(Instant.now());
        fact = factRepo.save(fact);

        // Append-only fact event log (corrections always create new events, never overwrite history)
        FactEventEntity evt = new FactEventEntity();
        evt.setSessionId(sessionId);
        evt.setFactKey(factKey);
        evt.setEventType(resolveEventType(fact.getState(), prevVal, normalizedValue));
        evt.setPreviousState(prevState);
        evt.setNewState(fact.getState().name());
        evt.setPreviousValue(prevVal);
        evt.setNewValue(normalizedValue);
        evt.setActor(fact.getUpdatedBy());
        evt.setReason(reason != null ? reason : "Manual citizen update");
        factEventRepo.save(evt);

        // Close open clarification events for this fact if confirmed
        if (fact.getState() == FactState.CONFIRMED || fact.getState() == FactState.NOT_APPLICABLE) {
            for (ClarificationEventEntity ce : clarificationRepo.findBySessionIdAndStatus(sessionId, "OPEN")) {
                if (ce.getFactKey().equals(factKey)) {
                    ce.setStatus("ANSWERED");
                    ce.setCitizenResponse(normalizedValue);
                    ce.setAnsweredAt(Instant.now());
                    clarificationRepo.save(ce);
                }
            }
        }

        auditService.record(sessionId, fact.getUpdatedBy(), "CITIZEN", "FACT", "FACT_" + fact.getState().name(),
                "CITIZEN_FACT", factKey, Map.of("previousValue", prevVal != null ? prevVal : "", "newValue", normalizedValue != null ? normalizedValue : ""));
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
    public Map<String, Object> answerClarification(
            UUID sessionId,
            String factKey,
            String answerValue,
            String reason
    ) {
        SessionEntity session = getSession(sessionId);
        boolean hasOpenClarification = clarificationRepo.findBySessionIdAndStatus(sessionId, "OPEN")
                .stream().anyMatch(event -> event.getFactKey().equals(factKey));
        CitizenFactEntity updated = confirmClarificationFact(
                session,
                factKey,
                answerValue,
                reason != null ? reason : "Answered clarification prompt",
                hasOpenClarification
        );
        saveCitizenClarificationMessage(session, updated);
        ImpactEvaluationResult evaluation = evaluateAndPersistImpact(session, "CLARIFICATION_ANSWERED:" + factKey);
        ConversationMessageEntity assistantMessage = saveAssistantMessage(
                sessionId,
                "Thank you. I recorded your confirmation. " + evaluation.citizenExplanation(),
                session.getPreferredLanguage(),
                List.of()
        );
        return Map.of(
                "updatedFact", updated,
                "impactEvaluation", evaluation,
                "assistantMessage", assistantMessage
        );
    }

    @Transactional
    public Map<String, Object> answerClarificationById(UUID clarificationId, String answerValue, String reason) {
        ClarificationEventEntity ce = clarificationRepo.findById(clarificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Clarification not found: " + clarificationId));
        if (!"OPEN".equals(ce.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "CLARIFICATION_NOT_OPEN",
                    "Clarification has already been answered or closed.");
        }
        SessionEntity session = getSession(ce.getSessionId());
        CitizenFactEntity updated = confirmClarificationFact(
                session,
                ce.getFactKey(),
                answerValue,
                reason != null ? reason : "Answered clarification " + clarificationId,
                true
        );
        saveCitizenClarificationMessage(session, updated);
        ImpactEvaluationResult eval = evaluateAndPersistImpact(session, "CLARIFICATION_ANSWERED:" + clarificationId);
        ConversationMessageEntity assistantMessage = saveAssistantMessage(
                session.getId(),
                "Thank you. I recorded your confirmation. " + eval.citizenExplanation(),
                session.getPreferredLanguage(),
                List.of()
        );
        return Map.of(
                "clarificationId", clarificationId,
                "updatedFact", updated,
                "impactEvaluation", eval,
                "assistantMessage", assistantMessage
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
        ImpactEvaluationResult eval = jigEngine.evaluate(spec, loadFactSnapshots(session.getId()));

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
        ImpactEvaluationResult.ClarificationPrompt prompt =
                eval.minimumClarification() != null
                        ? eval.minimumClarification()
                        : eval.citizenClarification();
        if (prompt != null) {
            String key = prompt.factKey();
            boolean alreadyOpen = clarificationRepo.findBySessionIdAndStatus(session.getId(), "OPEN")
                    .stream().anyMatch(c -> c.getFactKey().equals(key));
            if (!alreadyOpen) {
                ClarificationEventEntity ce = new ClarificationEventEntity();
                ce.setSessionId(session.getId());
                ce.setImpactEvaluationId(record.getId());
                ce.setFactKey(key);
                ce.setQuestionText(prompt.questionText());
                ce.setOptionsJson(toJson(prompt.options()));
                ce.setImpactSummary(prompt.impactSummary());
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

    public ImpactEvaluationResult evaluateCurrentImpact(SessionEntity session) {
        return jigEngine.evaluate(loadSessionSpec(session), loadFactSnapshots(session.getId()));
    }

    private Map<String, JourneyImpactGateEngine.FactSnapshot> loadFactSnapshots(UUID sessionId) {
        Map<String, JourneyImpactGateEngine.FactSnapshot> snapshots = new LinkedHashMap<>();
        for (CitizenFactEntity fact : factRepo.findBySessionIdOrderByFactKeyAsc(sessionId)) {
            snapshots.put(fact.getFactKey(), new JourneyImpactGateEngine.FactSnapshot(
                    fact.getFactKey(),
                    fact.getLabel(),
                    fact.getState(),
                    fact.getFactValue(),
                    fromJsonList(fact.getCandidateValuesJson()),
                    fact.isCritical()
            ));
        }
        return snapshots;
    }

    public ImpactEvaluationResult runEvaluationResponse(SessionEntity session, String reason) {
        return evaluateAndPersistImpact(session, reason);
    }

    private ClarificationEventEntity ensureClarification(
            SessionEntity session,
            ClarificationPlan plan
    ) {
        ensureContextFact(session.getId(), plan.factKey());
        ClarificationEventEntity existing = null;
        for (ClarificationEventEntity event :
                clarificationRepo.findBySessionIdAndStatus(session.getId(), "OPEN")) {
            if (plan.factKey().equals(event.getFactKey())) {
                existing = event;
            } else {
                event.setStatus("DISMISSED");
                event.setAnsweredAt(Instant.now());
                clarificationRepo.save(event);
            }
        }

        ClarificationEventEntity clarification = existing != null
                ? existing
                : new ClarificationEventEntity();
        clarification.setSessionId(session.getId());
        clarification.setFactKey(plan.factKey());
        clarification.setQuestionText(plan.questionText());
        clarification.setOptionsJson(toJson(plan.options()));
        clarification.setImpactSummary(plan.impactSummary());
        clarification.setStatus("OPEN");
        clarification.setCitizenResponse(null);
        clarification.setAskedAt(Instant.now());
        clarification.setAnsweredAt(null);
        return clarificationRepo.save(clarification);
    }

    private void closeOpenClarifications(UUID sessionId) {
        for (ClarificationEventEntity event :
                clarificationRepo.findBySessionIdAndStatus(sessionId, "OPEN")) {
            event.setStatus("DISMISSED");
            event.setAnsweredAt(Instant.now());
            clarificationRepo.save(event);
        }
    }

    private CitizenFactEntity confirmClarificationFact(
            SessionEntity session,
            String factKey,
            String answerValue,
            String reason,
            boolean hasOpenClarification
    ) {
        if (hasOpenClarification
                && ConversationFactCatalog.REPORTED_INCOME_PERIOD.equals(factKey)) {
            CitizenFactEntity amount = factRepo.findBySessionIdAndFactKey(
                    session.getId(), ConversationFactCatalog.REPORTED_INCOME_AMOUNT
            ).orElse(null);
            if (amount != null
                    && amount.getState() == FactState.CANDIDATE
                    && amount.getFactValue() != null
                    && !amount.getFactValue().isBlank()) {
                updateFactWithoutEvaluation(
                        session,
                        ConversationFactCatalog.REPORTED_INCOME_AMOUNT,
                        amount.getFactValue(),
                        FactState.CONFIRMED,
                        "CITIZEN",
                        "Citizen confirmed the stated amount while answering its period clarification"
                );
            }
        }
        return updateFactWithoutEvaluation(
                session, factKey, answerValue, FactState.CONFIRMED, "CITIZEN", reason
        );
    }

    private String normalizeReportedIncomeAmount(String value) {
        if (value == null || value.isBlank() || value.length() > 32) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE",
                    "Reported income must be a non-negative number.");
        }
        try {
            java.math.BigDecimal amount = new java.math.BigDecimal(value.trim().replace(",", ""));
            if (amount.signum() < 0) {
                throw new NumberFormatException("Negative amount");
            }
            return amount.stripTrailingZeros().toPlainString();
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE",
                    "Reported income must be a non-negative number.");
        }
    }

    private String normalizeReportedIncomePeriod(String value) {
        if (value == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE",
                    "Income period must be MONTHLY or ANNUAL.");
        }
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "MONTH", "MONTHLY", "PER MONTH" -> "MONTHLY";
            case "YEAR", "YEARLY", "ANNUAL", "ANNUALLY", "PER YEAR", "PER ANNUM" -> "ANNUAL";
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FACT_VALUE",
                    "Income period must be MONTHLY or ANNUAL.");
        };
    }

    private void saveCitizenClarificationMessage(SessionEntity session, CitizenFactEntity fact) {
        ConversationMessageEntity message = new ConversationMessageEntity();
        message.setSessionId(session.getId());
        message.setSender("CITIZEN");
        message.setModality("ACTION");
        message.setLanguageCode(session.getPreferredLanguage());
        message.setContent(switch (fact.getFactKey()) {
            case ConversationFactCatalog.REPORTED_INCOME_PERIOD ->
                    "Reported income period: " + ("MONTHLY".equals(fact.getFactValue()) ? "Monthly" : "Annual");
            default -> fact.getFactValue();
        });
        messageRepo.save(message);
    }

    private JourneySpecDefinition loadSessionSpec(SessionEntity session) {
        if (session.getServicePackId() != null) {
            return packLoader.loadById(session.getServicePackId(), java.time.LocalDate.now()).spec();
        }
        return packLoader.resolveActivePack(session.getJourneyKey(), session.getServicePackVersion(),
                java.time.LocalDate.now()).spec();
    }

    private void applyIntentClassification(
            UUID sessionId,
            CitizenIntentClassification classification
    ) {
        if (classification.hasNeed(CitizenIntent.INCOME_CERTIFICATE)) {
            for (String factKey : ConversationFactCatalog.incomeCertificateFactKeys()) {
                ensureContextFact(sessionId, factKey);
            }
        }
        for (Map.Entry<String, String> entry : classification.candidateFacts().entrySet()) {
            ensureContextFact(sessionId, entry.getKey());
            applyExtractedFact(
                    sessionId,
                    new GeminiSemanticService.ExtractedFact(
                            entry.getKey(),
                            entry.getValue(),
                            FactState.CANDIDATE,
                            "Deterministic citizen-intent classification"
                    )
            );
        }
    }

    private CitizenFactEntity ensureContextFact(UUID sessionId, String factKey) {
        Optional<CitizenFactEntity> existing = factRepo.findBySessionIdAndFactKey(sessionId, factKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        JourneySpecDefinition.FactDefinition def =
                ConversationFactCatalog.findGenericFactDefinition(factKey);
        if (def == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UNKNOWN_CONTEXT_FACT",
                    "No generic fact definition exists for '" + factKey + "'");
        }

        CitizenFactEntity fact = new CitizenFactEntity();
        fact.setSessionId(sessionId);
        fact.setFactKey(def.factKey());
        fact.setLabel(def.label());
        fact.setValueType(def.valueType());
        fact.setState(FactState.UNOBSERVED);
        fact.setCritical(false);
        fact.setSourceReference(def.sourceReference());
        fact.setCandidateValuesJson(toJson(def.allowedValues()));
        fact.setUpdatedBy("SYSTEM");
        return factRepo.save(fact);
    }

    private void applyExtractedFact(UUID sessionId, GeminiSemanticService.ExtractedFact ef) {
        Optional<CitizenFactEntity> opt = factRepo.findBySessionIdAndFactKey(sessionId, ef.factKey());
        if (opt.isEmpty()) {
            return;
        }
        CitizenFactEntity fact = opt.get();
        String existingValue = fact.getFactValue();
        String proposedValue = ef.proposedValue();
        boolean conflictingValue = proposedValue != null
                && existingValue != null
                && !proposedValue.equalsIgnoreCase(existingValue);

        if (fact.getState() == FactState.CONFIRMED) {
            if (ef.proposedState() == FactState.CONFLICTING || conflictingValue) {
                markExtractedConflict(sessionId, fact, proposedValue, ef.reason());
            }
            return;
        }

        if (fact.getState() == FactState.UNSUPPORTED
                || fact.getState() == FactState.NOT_APPLICABLE
                || fact.getState() == FactState.CONFLICTING) {
            return;
        }
        if (ef.proposedState() == FactState.CONFLICTING || conflictingValue) {
            markExtractedConflict(sessionId, fact, proposedValue, ef.reason());
            return;
        }

        if (fact.getState() == FactState.CANDIDATE
                && proposedValue != null
                && proposedValue.equalsIgnoreCase(existingValue)
                && ef.proposedState() == FactState.CANDIDATE) {
            return;
        }

        String previousState = fact.getState().name();
        if (proposedValue != null) {
            fact.setFactValue(proposedValue);
        }
        fact.setState(ef.proposedState() == FactState.CONFIRMED ? FactState.CANDIDATE : ef.proposedState());
        fact.setUpdatedBy("EXTRACTOR");
        fact.setNotes(ef.reason());
        fact.setUpdatedAt(Instant.now());
        factRepo.save(fact);
        logFactEvent(sessionId, ef.factKey(), "EXTRACTED", previousState, fact.getState().name(),
                existingValue, proposedValue, "EXTRACTOR", ef.reason());
    }

    private void markExtractedConflict(
            UUID sessionId,
            CitizenFactEntity fact,
            String proposedValue,
            String reason
    ) {
        String previousState = fact.getState().name();
        fact.setState(FactState.CONFLICTING);
        fact.setUpdatedBy("EXTRACTOR");
        String conflictDetail = proposedValue != null
                ? "New conflicting value: " + proposedValue + ". "
                : "";
        fact.setNotes(conflictDetail + (reason != null && !reason.isBlank()
                ? reason
                : "A new statement conflicts with the stored candidate or citizen-confirmed value."));
        fact.setUpdatedAt(Instant.now());
        factRepo.save(fact);
        logFactEvent(
                sessionId,
                fact.getFactKey(),
                "CONFLICT_DETECTED",
                previousState,
                FactState.CONFLICTING.name(),
                fact.getFactValue(),
                proposedValue,
                "EXTRACTOR",
                fact.getNotes()
        );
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
        String responseLanguage = normalizeSupportedLanguage(lang);
        SarvamTranslationService.TranslationResult translated =
                translationService.translateAssistantText(content, responseLanguage, "modern-colloquial");
        msg.setLanguageCode(responseLanguage);
        msg.setContent(translated.text());
        msg.setOriginalContent(translated.originalText());
        msg.setTranslationStatus(translated.status());
        msg.setCitationsJson(toJson(citations));
        return messageRepo.save(msg);
    }

    private String normalizeSupportedLanguage(String language) {
        if (language == null || language.isBlank()) {
            return "en-IN";
        }
        return switch (language.trim()) {
            case "en-IN", "hi-IN", "te-IN" -> language.trim();
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_LANGUAGE",
                    "Unsupported language. Choose en-IN, hi-IN, or te-IN.");
        };
    }

    private String localizedWelcome(String language, String english) {
        return switch (language) {
            case "hi-IN" -> "नमस्ते! मैं NAGRIK हूँ, आपका निर्णय-सुरक्षित सेवा तैयारी सहायक। बताइए कि आप किस प्रमाणपत्र की तैयारी कर रहे हैं—आप बोल सकते हैं या लिख सकते हैं। कोई भी चेकलिस्ट तय करने से पहले, मैं जाँचूँगा कि क्या कोई जानकारी परिणाम बदल सकती है।";
            case "te-IN" -> "నమస్తే! నేను NAGRIK, సేవా దరఖాస్తుకు సురక్షితంగా సిద్ధం కావడంలో సహాయపడతాను. మీరు ఏ ధృవపత్రం కోసం సిద్ధమవుతున్నారో వాయిస్‌లో లేదా టెక్స్ట్‌లో చెప్పండి. చెక్‌లిస్ట్‌ను ఖరారు చేసే ముందు, ఏదైనా సమాచారం ఫలితాన్ని మార్చుతుందో నేను పరిశీలిస్తాను.";
            default -> english;
        };
    }

    private boolean shouldUseDeterministicFastPath(
            String text,
            GeminiSemanticService.ExtractionResponse deterministic
    ) {
        if (deterministic.facts().isEmpty()) {
            String lower = text.toLowerCase(Locale.ROOT);
            return text.length() <= 300 && containsAny(lower,
                    "what documents", "which documents", "documents required", "how to apply",
                    "scholarship application", "epass", "e-pass", "post-matric scholarship",
                    "ఏ పత్రాలు", "ఏ డాక్యుమెంట్లు", "దరఖాస్తు ఎలా", "పోస్ట్ మెట్రిక్", "స్కాలర్‌షిప్",
                    "दस्तावेज़", "छात्रवृत्ति", "कैसे आवेदन", "कौन से कागज़");
        }
        boolean onlyReportedIncome = deterministic.facts().stream()
                .allMatch(fact -> ConversationFactCatalog.REPORTED_INCOME_AMOUNT.equals(fact.factKey())
                        || ConversationFactCatalog.REPORTED_INCOME_PERIOD.equals(fact.factKey()));
        if (!onlyReportedIncome) {
            return true;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "my name", "my category", "my caste", "i am", "i have",
                "मेरी श्रेणी", "मेरी जाति", "मैं", "आधार", "बैंक", "पासबुक", "मोबाइल",
                "నా వర్గం", "నా కేటగిరి", "నేను", "నాకు", "ఆధార్", "బ్యాంకు",
                "పాస్‌బుక్", "మొబైల్", "కోర్సు", "ప్రవేశం", "చదువు")) {
            return false;
        }
        return !java.util.regex.Pattern.compile("(?<![\\p{L}\\p{N}])(?:sc|st|bc|ebc)(?![\\p{L}\\p{N}])",
                        java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE)
                .matcher(lower)
                .find();
    }

    private StringBuilder buildCitizenReply(
            JourneySpecDefinition activeSpec,
            ImpactEvaluationResult eval,
            List<GeminiSemanticService.ExtractedFact> extractedFacts,
            CitizenIntentClassification intent,
            ClarificationPlan clarificationPlan
    ) {
        StringBuilder reply = new StringBuilder();
        if (!extractedFacts.isEmpty()) {
            reply.append("I noted candidate detail(s) from your message. ")
                    .append("Please confirm them in the Facts panel — I will never silently assume ")
                    .append("unconfirmed critical facts.\n\n");
        }

        if (clarificationPlan != null) {
            reply.append(clarificationPlan.questionText());
            if (clarificationPlan.impactSummary() != null
                    && !clarificationPlan.impactSummary().isBlank()) {
                reply.append("\n").append(clarificationPlan.impactSummary());
            }
            return reply;
        }

        ImpactEvaluationResult.ClarificationPrompt prompt =
                eval.minimumClarification() != null
                        ? eval.minimumClarification()
                        : eval.citizenClarification();

        boolean ePassNavigation = intent.isScholarshipIntent()
                && activeSpec != null
                && "telangana-epass-pms-fresh-2026-27".equals(activeSpec.journeyKey())
                && eval.decisionStatus() == ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED;
        if (ePassNavigation) {
            reply.append("I can help you prepare for ")
                    .append(activeSpec.title())
                    .append(".\n\n")
                    .append(eval.citizenExplanation())
                    .append("\n\n")
                    .append("We can still prepare the information and documents supported by verified ")
                    .append("official requirements.");
        } else if (intent.isStandaloneIncomeCertificateIntent()) {
            reply.append("I recognized your request for an income certificate. ")
                    .append("I can help organize the request, but verified standalone certificate ")
                    .append("rules are not available in this phase.");
        } else if (intent.hasNeed(CitizenIntent.FINANCIAL_ASSISTANCE)) {
            reply.append("I recognized a request for financial assistance. ")
                    .append("I will keep the request separate from official eligibility decisions ")
                    .append("and only use confirmed facts for consequential guidance.");
        } else {
            reply.append(eval.citizenExplanation());
        }

        if (prompt != null) {
            reply.append("\n\n").append(prompt.questionText());
            if (prompt.impactSummary() != null && !prompt.impactSummary().isBlank()) {
                reply.append("\nWhy this matters: ").append(prompt.impactSummary());
            }
        }
        return reply;
    }

    private boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.contains(phrase)) {
                return true;
            }
        }
        return false;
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
