package in.tekmaan.nagrik.journey;

import java.util.List;
import java.util.Map;

/**
 * Material output signature produced for a concrete fact assignment.
 * Comparing signatures across counterfactual alternatives tells JIG whether uncertainty
 * changes the citizen's real journey outcome.
 *
 * Preserves evaluated document statuses and rule/document/fact source citations.
 */
public record OutputSignature(
        String pathway,
        List<String> requiredInformation,
        List<String> documentChecklist,
        Map<String, String> mockApplicationFields,
        String nextPermittedAction,
        List<JourneySpecDefinition.EvaluatedDocument> evaluatedDocuments,
        List<JourneySpecDefinition.SourceCitation> citations
) {
    /**
     * Backward-compatible 5-arg constructor for concise tests.
     */
    public OutputSignature(
            String pathway,
            List<String> requiredInformation,
            List<String> documentChecklist,
            Map<String, String> mockApplicationFields,
            String nextPermittedAction
    ) {
        this(pathway, requiredInformation, documentChecklist, mockApplicationFields,
                nextPermittedAction, List.of(), List.of());
    }
}
