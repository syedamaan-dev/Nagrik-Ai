package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.FactValueType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class JourneyImpactGateEngineTest {

    private final SyntheticJourneyCatalog catalog = new SyntheticJourneyCatalog();
    private final CriticalFactMapper factMapper = new CriticalFactMapper();
    private final CounterfactualOutcomeEvaluator counterfactualEvaluator = new CounterfactualOutcomeEvaluator(factMapper);
    private final OutcomeAwareClarificationService clarificationService = new OutcomeAwareClarificationService(factMapper);
    private final SelectiveWorkflowContainmentService containmentService = new SelectiveWorkflowContainmentService(factMapper);
    private final JourneyImpactGateEngine engine = new JourneyImpactGateEngine(
            factMapper, counterfactualEvaluator, clarificationService, containmentService);

    @Test
    void detectsDivergenceAndContainsOnlyDependentNodes() {
        var spec = catalog.getDemoSpec();
        var facts = Map.of(
                "service_type", new JourneyImpactGateEngine.FactSnapshot(
                        "service_type", "Certificate Service Type", FactState.CANDIDATE,
                        "INCOME_CERTIFICATE", List.of("INCOME_CERTIFICATE", "RESIDENCE_CERTIFICATE"), true
                )
        );

        ImpactEvaluationResult result = engine.evaluate(spec, facts);

        assertEquals(ImpactEvaluationResult.DecisionStatus.CONTAINED_WITH_PARTIAL_PROGRESS, result.decisionStatus());
        assertTrue(result.materialDivergenceDetected());
        assertTrue(result.runnableNodeKeys().contains("identity_intake"));
        assertTrue(result.runnableNodeKeys().contains("human_referral_ready"));
        assertTrue(result.heldNodeKeys().contains("pathway_selection"));
        assertTrue(result.heldNodeKeys().contains("document_checklist"));
        assertTrue(result.heldNodeKeys().contains("mock_application_draft"));
        assertEquals("HELD_PENDING_CONFIRMATION", result.resolvedSignature().mockApplicationFields().get("service_type"));
        assertEquals("ASK_MINIMUM_CLARIFICATION", result.resolvedSignature().nextPermittedAction());
        assertNotNull(result.minimumClarification());
        assertEquals("service_type", result.minimumClarification().factKey());
    }

    @Test
    void stopsAndRefersOnUnsupportedCriticalFact() {
        var spec = catalog.getDemoSpec();
        var facts = Map.of(
                "service_type", new JourneyImpactGateEngine.FactSnapshot(
                        "service_type", "Certificate Service Type", FactState.UNSUPPORTED,
                        "UNKNOWN_SPECIAL_CASE", List.of(), true
                )
        );

        ImpactEvaluationResult result = engine.evaluate(spec, facts);

        assertEquals(ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED, result.decisionStatus());
        assertTrue(result.heldNodeKeys().contains("mock_application_draft"));
        assertTrue(result.runnableNodeKeys().contains("human_referral_ready"));
        assertEquals("STOPPED_UNSUPPORTED", result.resolvedSignature().mockApplicationFields().get("service_type"));
        assertEquals("REFER_TO_HUMAN", result.resolvedSignature().nextPermittedAction());
        assertNull(result.minimumClarification());
    }

    @Test
    void allowsSafeProceedAndResumesWorkflowWhenAllCriticalFactsConfirmed() {
        var spec = catalog.getDemoSpec();

        // First: income_source unresolved for INCOME_CERTIFICATE => contained
        var partialFacts = Map.of(
                "service_type", new JourneyImpactGateEngine.FactSnapshot(
                        "service_type", "Certificate Service Type", FactState.CONFIRMED,
                        "INCOME_CERTIFICATE", List.of(), true
                ),
                "application_mode", new JourneyImpactGateEngine.FactSnapshot(
                        "application_mode", "Application Mode", FactState.CONFIRMED,
                        "FRESH", List.of(), true
                ),
                "locality_type", new JourneyImpactGateEngine.FactSnapshot(
                        "locality_type", "Residential Locality Type", FactState.CONFIRMED,
                        "URBAN", List.of(), true
                )
        );
        ImpactEvaluationResult heldResult = engine.evaluate(spec, partialFacts);
        assertEquals(ImpactEvaluationResult.DecisionStatus.CONTAINED_WITH_PARTIAL_PROGRESS, heldResult.decisionStatus());
        assertTrue(heldResult.heldNodeKeys().contains("document_checklist"));
        assertEquals("income_source", heldResult.minimumClarification().factKey());

        // Then: confirm income_source => workflow resumes completely
        var confirmedFacts = Map.of(
                "service_type", partialFacts.get("service_type"),
                "application_mode", partialFacts.get("application_mode"),
                "locality_type", partialFacts.get("locality_type"),
                "income_source", new JourneyImpactGateEngine.FactSnapshot(
                        "income_source", "Primary Income Source", FactState.CONFIRMED,
                        "SALARIED", List.of(), true
                )
        );
        ImpactEvaluationResult resumedResult = engine.evaluate(spec, confirmedFacts);
        assertEquals(ImpactEvaluationResult.DecisionStatus.SAFE_TO_PROCEED, resumedResult.decisionStatus());
        assertFalse(resumedResult.materialDivergenceDetected());
        assertTrue(resumedResult.heldNodeKeys().isEmpty());
        assertNull(resumedResult.minimumClarification());
        assertEquals("PREPARE_MOCK_CASE_FILE", resumedResult.resolvedSignature().nextPermittedAction());
        assertTrue(resumedResult.resolvedSignature().documentChecklist().stream()
                .anyMatch(d -> d.toLowerCase().contains("salary")));
    }

    @Test
    void skipsIrrelevantIncomeSourceForResidenceCertificate() {
        var spec = catalog.getDemoSpec();
        var facts = Map.of(
                "service_type", new JourneyImpactGateEngine.FactSnapshot(
                        "service_type", "Certificate Service Type", FactState.CONFIRMED,
                        "RESIDENCE_CERTIFICATE", List.of(), true
                ),
                "application_mode", new JourneyImpactGateEngine.FactSnapshot(
                        "application_mode", "Application Mode", FactState.CONFIRMED,
                        "FRESH", List.of(), true
                ),
                "locality_type", new JourneyImpactGateEngine.FactSnapshot(
                        "locality_type", "Residential Locality Type", FactState.CONFIRMED,
                        "URBAN", List.of(), true
                )
        );

        ImpactEvaluationResult result = engine.evaluate(spec, facts);

        assertEquals(ImpactEvaluationResult.DecisionStatus.SAFE_TO_PROCEED, result.decisionStatus());
        assertFalse(result.affectedFactKeys().contains("income_source"));
        assertTrue(result.heldNodeKeys().isEmpty());
        assertNull(result.minimumClarification());
    }

    @Test
    void treatsEquivalentCounterfactualOutcomesAsNonDivergent() {
        OutputSignature sigA = new OutputSignature(
                "SERVICE_A :: FRESH :: URBAN",
                List.of("Identity proof"),
                List.of("ID Card"),
                Map.of("service_type", "SERVICE_A"),
                "PREPARE_MOCK_CASE_FILE"
        );
        OutputSignature sigB = new OutputSignature(
                "SERVICE_A :: FRESH :: URBAN",
                List.of("Identity proof"),
                List.of("ID Card"),
                Map.of("service_type", "SERVICE_A"),
                "PREPARE_MOCK_CASE_FILE"
        );

        var report = counterfactualEvaluator.compareSignatures("non_material_fact", List.of(sigA, sigB));
        assertFalse(report.hasMaterialDifference());
        assertFalse(report.pathwayDiffers());
        assertFalse(report.checklistDiffers());
        assertFalse(report.applicationFieldsDiffer());
        assertFalse(report.permittedActionDiffers());

        // Outcome-aware clarification must avoid unnecessary questions
        var prompt = clarificationService.selectMinimumClarification(
                catalog.getDemoSpec(), Set.of(), List.of(), Map.of());
        assertNull(prompt);
    }

    @Test
    void detectsSpecificMaterialDifferenceDimensions() {
        OutputSignature salaried = new OutputSignature(
                "INCOME_CERTIFICATE :: FRESH :: URBAN",
                List.of("Identity"),
                List.of("Salary slips"),
                Map.of("income_source", "SALARIED"),
                "PREPARE_MOCK_CASE_FILE"
        );
        OutputSignature selfEmployed = new OutputSignature(
                "INCOME_CERTIFICATE :: FRESH :: URBAN",
                List.of("Identity"),
                List.of("Self-declaration", "Bank summary"),
                Map.of("income_source", "SELF_EMPLOYED"),
                "PREPARE_MOCK_CASE_FILE"
        );

        var report = counterfactualEvaluator.compareSignatures("income_source", List.of(salaried, selfEmployed));
        assertTrue(report.hasMaterialDifference());
        assertFalse(report.pathwayDiffers());
        assertTrue(report.checklistDiffers());
        assertTrue(report.applicationFieldsDiffer());
        assertFalse(report.permittedActionDiffers());
    }

    @Test
    void minimumClarificationPrioritizesHighestImpactFact() {
        var spec = catalog.getDemoSpec();
        // service_type blocks 3 nodes (pathway_selection, document_checklist, mock_application_draft)
        // application_mode blocks 2 nodes (pathway_selection, mock_application_draft)
        var prompt = clarificationService.selectMinimumClarification(
                spec,
                Set.of("application_mode", "service_type"),
                List.of(),
                Map.of()
        );
        assertNotNull(prompt);
        assertEquals("service_type", prompt.factKey());
    }

    @Test
    void validatesFactTypesAndStateTransitions() {
        var enumDef = new JourneySpecDefinition.FactDefinition(
                "service_type", "Service Type", FactValueType.ENUM, true,
                List.of("INCOME_CERTIFICATE", "RESIDENCE_CERTIFICATE"), "SYN-001", "?", "impact"
        );
        assertTrue(factMapper.validateFactValue(enumDef, "INCOME_CERTIFICATE").valid());
        assertFalse(factMapper.validateFactValue(enumDef, "PASSPORT").valid());

        var dateDef = new JourneySpecDefinition.FactDefinition(
                "issue_date", "Issue Date", FactValueType.DATE, false, List.of(), "SYN-001", "?", "impact"
        );
        assertTrue(factMapper.validateFactValue(dateDef, "2026-01-15").valid());
        assertFalse(factMapper.validateFactValue(dateDef, "15/01/2026").valid());

        var numDef = new JourneySpecDefinition.FactDefinition(
                "annual_income", "Annual Income", FactValueType.NUMBER, false, List.of(), "SYN-001", "?", "impact"
        );
        assertTrue(factMapper.validateFactValue(numDef, "120000").valid());
        assertFalse(factMapper.validateFactValue(numDef, "not-a-number").valid());

        // Fact state transitions
        assertTrue(factMapper.isTransitionAllowed(FactState.UNOBSERVED, FactState.CANDIDATE));
        assertTrue(factMapper.isTransitionAllowed(FactState.CANDIDATE, FactState.CONFIRMED));
        assertTrue(factMapper.isTransitionAllowed(FactState.CONFIRMED, FactState.CONFIRMED)); // correction creates new event
        assertTrue(factMapper.isTransitionAllowed(FactState.CONFIRMED, FactState.CONFLICTING));
        assertFalse(factMapper.isTransitionAllowed(FactState.CONFIRMED, FactState.UNOBSERVED));
        assertFalse(factMapper.isTransitionAllowed(FactState.CANDIDATE, FactState.UNOBSERVED));
    }

    @Test
    void serviceJourneySpecExposesRequiredOptionalAndDependencies() {
        var spec = catalog.getDemoSpec();
        assertTrue(spec.syntheticFixture());
        assertTrue(spec.fixtureNotice().contains("DEVELOPMENT ONLY"));
        assertEquals(4, spec.requiredFacts().size());
        assertEquals(1, spec.optionalFacts().size());
        assertFalse(spec.rules().isEmpty());
        assertFalse(spec.requiredDocuments().isEmpty());
        assertFalse(spec.unsupportedConditions().isEmpty());

        var deps = factMapper.getWorkflowDependenciesByFact(spec);
        assertEquals(3, deps.get("service_type").size());
        assertEquals(0, deps.get("applicant_full_name").size());
    }
}
