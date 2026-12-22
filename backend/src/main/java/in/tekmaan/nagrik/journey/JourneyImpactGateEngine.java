package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.facts.FactState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/**
 * Deterministic Journey-Impact Gate (JIG) Engine (service-pack agnostic).
 * Orchestrates:
 * 1. CriticalFactMapper
 * 2. CounterfactualOutcomeEvaluator
 * 3. OutcomeAwareClarificationService
 * 4. SelectiveWorkflowContainmentService
 *
 * NOTE: Zero LLM calls and zero hardcoded SyntheticJourneyCatalog references.
 */
@Component
public class JourneyImpactGateEngine {

    private final CriticalFactMapper criticalFactMapper;
    private final CounterfactualOutcomeEvaluator counterfactualEvaluator;
    private final OutcomeAwareClarificationService clarificationService;
    private final SelectiveWorkflowContainmentService containmentService;

    @Autowired
    public JourneyImpactGateEngine(
            CriticalFactMapper criticalFactMapper,
            CounterfactualOutcomeEvaluator counterfactualEvaluator,
            OutcomeAwareClarificationService clarificationService,
            SelectiveWorkflowContainmentService containmentService
    ) {
        this.criticalFactMapper = criticalFactMapper;
        this.counterfactualEvaluator = counterfactualEvaluator;
        this.clarificationService = clarificationService;
        this.containmentService = containmentService;
    }

    public JourneyImpactGateEngine() {
        this.criticalFactMapper = new CriticalFactMapper();
        this.counterfactualEvaluator = new CounterfactualOutcomeEvaluator(this.criticalFactMapper);
        this.clarificationService = new OutcomeAwareClarificationService(this.criticalFactMapper);
        this.containmentService = new SelectiveWorkflowContainmentService(this.criticalFactMapper);
    }

    public record FactSnapshot(
            String factKey,
            String label,
            FactState state,
            String value,
            List<String> candidateValues,
            boolean critical
    ) {}

    public ImpactEvaluationResult evaluate(
            JourneySpecDefinition spec,
            Map<String, FactSnapshot> currentFacts
    ) {
        return evaluate(spec, currentFacts, LocalDate.now());
    }

    public ImpactEvaluationResult evaluate(
            JourneySpecDefinition spec,
            Map<String, FactSnapshot> currentFacts,
            LocalDate asOfDate
    ) {
        boolean packExpired = spec.isExpired(asOfDate);

        // 1. Detect UNSUPPORTED critical facts -> hard stop and human referral
        List<String> unsupportedFacts = currentFacts.values().stream()
                .filter(f -> f.critical() && f.state() == FactState.UNSUPPORTED)
                .map(FactSnapshot::factKey)
                .sorted()
                .toList();

        Map<String, String> confirmedValues = new LinkedHashMap<>();
        List<String> unresolvedCriticalKeys = new ArrayList<>();

        for (JourneySpecDefinition.FactDefinition def : criticalFactMapper.getRequiredFacts(spec)) {
            FactSnapshot snap = currentFacts.get(def.factKey());
            if (snap != null && snap.state() == FactState.CONFIRMED
                    && snap.value() != null && !snap.value().isBlank()) {
                confirmedValues.put(def.factKey(), snap.value().toUpperCase(Locale.ROOT));
            } else if (snap != null && snap.state() == FactState.NOT_APPLICABLE) {
                confirmedValues.put(def.factKey(), "NOT_APPLICABLE");
            } else {
                unresolvedCriticalKeys.add(def.factKey());
            }
        }
        for (JourneySpecDefinition.FactDefinition def : criticalFactMapper.getOptionalFacts(spec)) {
            FactSnapshot snap = currentFacts.get(def.factKey());
            if (snap != null && snap.state() == FactState.CONFIRMED
                    && snap.value() != null && !snap.value().isBlank()) {
                confirmedValues.put(def.factKey(), snap.value());
            }
        }

        // 2. Counterfactual Outcome Evaluation (plus detection of UNKNOWN/CONFLICTING/EXPIRED rules)
        CounterfactualOutcomeEvaluator.EvaluationSummary cfSummary =
                counterfactualEvaluator.evaluateCounterfactuals(
                        spec, confirmedValues, unresolvedCriticalKeys, currentFacts);

        Set<String> materiallyDivergentFactKeys = cfSummary.materiallyDivergentFactKeys();
        List<String> containedRuleKeys = cfSummary.containedRuleKeys();

        // 3. Selective Workflow Containment
        SelectiveWorkflowContainmentService.ContainmentDecision containment =
                containmentService.evaluateContainment(
                        spec, confirmedValues, unresolvedCriticalKeys, materiallyDivergentFactKeys,
                        unsupportedFacts, containedRuleKeys, packExpired);

        // 4. Outcome-Aware Clarification (suppressed on hard stop/expired pack)
        ImpactEvaluationResult.ClarificationPrompt minClarification = (packExpired || !containedRuleKeys.isEmpty())
                ? null
                : clarificationService.selectMinimumClarification(
                        spec, materiallyDivergentFactKeys, unsupportedFacts, currentFacts);
        ImpactEvaluationResult.ClarificationPrompt citizenClarification =
                clarificationService.selectCitizenClarification(
                        spec, materiallyDivergentFactKeys, currentFacts);

        // 5. Compute and sanitize resolved output signature (preserving citations & document statuses)
        OutputSignature rawSignature = counterfactualEvaluator.computeSignature(spec, confirmedValues);
        OutputSignature resolvedSignature = containmentService.sanitizeOutputSignature(
                rawSignature, confirmedValues, materiallyDivergentFactKeys,
                unsupportedFacts, containedRuleKeys, packExpired);

        ImpactEvaluationResult.DecisionStatus status;
        String explanation;
        String citizenExplanation;
        if (packExpired) {
            status = ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED;
            explanation = "Active service pack '" + spec.journeyKey() + "' v" + spec.version()
                    + " expired on " + spec.effectiveTo() + ". Dependent steps are stopped pending updated verification.";
            citizenExplanation = "This service preparation is paused because the available service information is out of date. "
                    + "Please refer to the official service office for updated requirements.";
        } else if (!unsupportedFacts.isEmpty()) {
            status = ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED;
            explanation = "One or more critical facts are marked UNSUPPORTED (" + String.join(", ", unsupportedFacts)
                    + "). Dependent steps are stopped and human referral is recommended.";
            citizenExplanation = "A critical detail is marked for human review. "
                    + "We will keep the preparation safe and show the verified requirements without claiming eligibility.";
        } else if (!containedRuleKeys.isEmpty()) {
            status = ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED;
            explanation = "One or more consequential rules are UNKNOWN, CONFLICTING, EXPIRED, or UNSUPPORTED ("
                    + String.join(", ", containedRuleKeys)
                    + "). Dependent steps are contained and human verification is required.";
            citizenExplanation = "Some eligibility conditions cannot be sufficiently verified from the available official sources. "
                    + "I cannot confirm scholarship eligibility or approval, but I can still help prepare verified information and documents.";
        } else if (!materiallyDivergentFactKeys.isEmpty() && !containment.runnableNodeKeys().isEmpty()) {
            status = ImpactEvaluationResult.DecisionStatus.CONTAINED_WITH_PARTIAL_PROGRESS;
            explanation = "Counterfactual evaluation found material outcome divergence for: "
                    + String.join(", ", materiallyDivergentFactKeys)
                    + ". Dependent steps are held while independent steps remain runnable.";
            citizenExplanation = "Some details can change the preparation pathway. "
                    + "Independent steps can continue while the dependent steps remain on hold.";
        } else if (!materiallyDivergentFactKeys.isEmpty()) {
            status = ImpactEvaluationResult.DecisionStatus.CLARIFICATION_REQUIRED;
            explanation = "Clarification required for: " + String.join(", ", materiallyDivergentFactKeys) + ".";
            citizenExplanation = "I need one targeted detail before I can safely continue.";
        } else {
            status = ImpactEvaluationResult.DecisionStatus.SAFE_TO_PROCEED;
            explanation = "No material outcome divergence remains. All workflow steps are safe to proceed for citizen readiness review.";
            citizenExplanation = "The available critical details are confirmed. "
                    + "Your service-readiness checklist and mock summary are ready for review.";
        }

        return new ImpactEvaluationResult(
                status,
                !materiallyDivergentFactKeys.isEmpty(),
                new ArrayList<>(materiallyDivergentFactKeys),
                cfSummary.scenarios(),
                resolvedSignature,
                containment.heldNodeKeys(),
                containment.runnableNodeKeys(),
                containment.holdReasons(),
                minClarification,
                explanation,
                citizenExplanation,
                citizenClarification,
                resolvedSignature != null ? resolvedSignature.citations() : List.of(),
                containedRuleKeys,
                spec.journeyKey(),
                spec.version(),
                spec.syntheticFixture()
        );
    }

    public OutputSignature computeSignature(Map<String, String> facts) {
        return counterfactualEvaluator.computeSignature(null, facts);
    }
}
