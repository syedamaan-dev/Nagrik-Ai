package in.tekmaan.nagrik.journey;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * OutcomeAwareClarificationService — JIG Component C.
 *
 * Responsibilities:
 * - Identifies the minimum clarification needed to resolve material outcome divergence.
 * - Prioritizes the critical fact that impacts the most dependent workflow nodes.
 * - Generates clear, citizen-friendly clarification prompts.
 * - Avoids unnecessary questions when counterfactual outcomes are equivalent.
 */
@Component
public class OutcomeAwareClarificationService {

    private final CriticalFactMapper factMapper;

    public OutcomeAwareClarificationService(CriticalFactMapper factMapper) {
        this.factMapper = factMapper;
    }

    /**
     * Selects the single highest-impact clarification prompt among materially divergent facts.
     * Returns null when no clarification is needed (e.g., outcomes are equivalent or unsupported stop triggered).
     */
    public ImpactEvaluationResult.ClarificationPrompt selectMinimumClarification(
            JourneySpecDefinition spec,
            Set<String> materiallyDivergentFactKeys,
            List<String> unsupportedFactKeys,
            Map<String, JourneyImpactGateEngine.FactSnapshot> currentFacts
    ) {
        // Hard stop takes precedence over asking clarifying questions
        if (unsupportedFactKeys != null && !unsupportedFactKeys.isEmpty()) {
            return null;
        }
        // Equivalent outcomes / no material divergence => do not ask unnecessary questions
        if (materiallyDivergentFactKeys == null || materiallyDivergentFactKeys.isEmpty()) {
            return null;
        }

        Map<String, List<String>> depsByFact = factMapper.getWorkflowDependenciesByFact(spec);

        // Pick the divergent fact that unlocks the most downstream workflow nodes (preserving spec order on ties)
        String chosenKey = materiallyDivergentFactKeys.stream()
                .max(Comparator.comparingInt(fk -> depsByFact.getOrDefault(fk, List.of()).size()))
                .orElse(materiallyDivergentFactKeys.iterator().next());

        JourneySpecDefinition.FactDefinition def = factMapper.findFactDefinition(spec, chosenKey).orElse(null);
        if (def == null) {
            return null;
        }

        JourneyImpactGateEngine.FactSnapshot snap = currentFacts.get(chosenKey);
        List<String> options = (snap != null && snap.candidateValues() != null && !snap.candidateValues().isEmpty())
                ? snap.candidateValues()
                : def.allowedValues();

        return new ImpactEvaluationResult.ClarificationPrompt(
                def.factKey(),
                def.clarificationQuestion(),
                options != null ? options : List.of(),
                def.impactExplanation()
        );
    }

    public ImpactEvaluationResult.ClarificationPrompt selectCitizenClarification(
            JourneySpecDefinition spec,
            Set<String> materiallyDivergentFactKeys,
            Map<String, JourneyImpactGateEngine.FactSnapshot> currentFacts
    ) {
        if (materiallyDivergentFactKeys == null || materiallyDivergentFactKeys.isEmpty()) {
            return null;
        }

        Map<String, List<String>> depsByFact = factMapper.getWorkflowDependenciesByFact(spec);
        String chosenKey = materiallyDivergentFactKeys.stream()
                .max(Comparator.comparingInt(fk -> depsByFact.getOrDefault(fk, List.of()).size()))
                .orElse(materiallyDivergentFactKeys.iterator().next());

        JourneySpecDefinition.FactDefinition def =
                factMapper.findFactDefinition(spec, chosenKey).orElse(null);
        if (def == null || def.clarificationQuestion() == null
                || def.clarificationQuestion().isBlank()) {
            return null;
        }

        JourneyImpactGateEngine.FactSnapshot snap = currentFacts.get(chosenKey);
        List<String> options = snap != null && snap.candidateValues() != null
                && !snap.candidateValues().isEmpty()
                ? snap.candidateValues()
                : def.allowedValues();

        return new ImpactEvaluationResult.ClarificationPrompt(
                def.factKey(),
                def.clarificationQuestion(),
                options != null ? options : List.of(),
                def.impactExplanation()
        );
    }
}
