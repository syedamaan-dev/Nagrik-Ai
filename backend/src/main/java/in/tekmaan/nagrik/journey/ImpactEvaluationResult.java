package in.tekmaan.nagrik.journey;

import java.util.List;
import java.util.Map;

public record ImpactEvaluationResult(
        DecisionStatus decisionStatus,
        boolean materialDivergenceDetected,
        List<String> affectedFactKeys,
        List<ScenarioOutcome> scenarios,
        OutputSignature resolvedSignature,
        List<String> heldNodeKeys,
        List<String> runnableNodeKeys,
        Map<String, String> nodeHoldReasons,
        ClarificationPrompt minimumClarification,
        String explanation,
        String citizenExplanation,
        ClarificationPrompt citizenClarification,
        List<JourneySpecDefinition.SourceCitation> citations,
        List<String> containedRuleKeys,
        String packKey,
        String packVersion,
        boolean syntheticPack
) {
    public enum DecisionStatus {
        SAFE_TO_PROCEED,
        CLARIFICATION_REQUIRED,
        CONTAINED_WITH_PARTIAL_PROGRESS,
        STOPPED_AND_REFERRED
    }

    public record ScenarioOutcome(
            String scenarioLabel,
            String variedFactKey,
            String variedFactValue,
            OutputSignature signature
    ) {}

    public record ClarificationPrompt(
            String factKey,
            String questionText,
            List<String> options,
            String impactSummary
    ) {}

    /**
     * Backward-compatible 10-arg constructor.
     */
    public ImpactEvaluationResult(
            DecisionStatus decisionStatus,
            boolean materialDivergenceDetected,
            List<String> affectedFactKeys,
            List<ScenarioOutcome> scenarios,
            OutputSignature resolvedSignature,
            List<String> heldNodeKeys,
            List<String> runnableNodeKeys,
            Map<String, String> nodeHoldReasons,
            ClarificationPrompt minimumClarification,
            String explanation
    ) {
        this(decisionStatus, materialDivergenceDetected, affectedFactKeys, scenarios,
                resolvedSignature, heldNodeKeys, runnableNodeKeys, nodeHoldReasons,
                minimumClarification, explanation, explanation, null,
                List.of(), List.of(), null, null, false);
    }
}
