package in.tekmaan.nagrik.journey;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * SelectiveWorkflowContainmentService — JIG Component D (service-pack agnostic).
 *
 * Holds only workflow nodes dependent on unresolved/divergent critical facts,
 * or non-independent nodes when a critical fact is UNSUPPORTED, a pack is expired,
 * or a consequential rule is UNKNOWN/CONFLICTING/EXPIRED/UNSUPPORTED.
 * Independent workflow nodes remain runnable.
 */
@Component
public class SelectiveWorkflowContainmentService {

    private final CriticalFactMapper factMapper;

    public SelectiveWorkflowContainmentService(CriticalFactMapper factMapper) {
        this.factMapper = factMapper;
    }

    public record ContainmentDecision(
            List<String> heldNodeKeys,
            List<String> runnableNodeKeys,
            Map<String, String> holdReasons
    ) {}

    public ContainmentDecision evaluateContainment(
            JourneySpecDefinition spec,
            Map<String, String> confirmedValues,
            List<String> unresolvedCriticalKeys,
            Set<String> materiallyDivergentFactKeys,
            List<String> unsupportedFactKeys
    ) {
        return evaluateContainment(spec, confirmedValues, unresolvedCriticalKeys,
                materiallyDivergentFactKeys, unsupportedFactKeys, List.of(), false);
    }

    public ContainmentDecision evaluateContainment(
            JourneySpecDefinition spec,
            Map<String, String> confirmedValues,
            List<String> unresolvedCriticalKeys,
            Set<String> materiallyDivergentFactKeys,
            List<String> unsupportedFactKeys,
            List<String> containedRuleKeys,
            boolean packExpired
    ) {
        List<String> heldNodes = new ArrayList<>();
        List<String> runnableNodes = new ArrayList<>();
        Map<String, String> holdReasons = new LinkedHashMap<>();

        boolean hasRuleContainment = containedRuleKeys != null && !containedRuleKeys.isEmpty();

        for (JourneySpecDefinition.WorkflowNodeDefinition node : spec.workflowNodes()) {
            List<String> blockingFacts = node.dependsOnFacts().stream()
                    .filter(fk -> materiallyDivergentFactKeys.contains(fk)
                            || unresolvedCriticalKeys.contains(fk)
                            || unsupportedFactKeys.contains(fk))
                    .filter(fk -> factMapper.isFactApplicable(spec, fk, confirmedValues))
                    .toList();

            if (packExpired && !node.canProceedIndependently()) {
                heldNodes.add(node.nodeKey());
                holdReasons.put(node.nodeKey(), "Stopped because the active service pack has expired and requires re-verification.");
            } else if (!unsupportedFactKeys.isEmpty() && !node.canProceedIndependently()) {
                heldNodes.add(node.nodeKey());
                holdReasons.put(node.nodeKey(),
                        "Stopped due to unsupported critical fact(s): " + String.join(", ", unsupportedFactKeys));
            } else if (hasRuleContainment && !node.canProceedIndependently()) {
                heldNodes.add(node.nodeKey());
                holdReasons.put(node.nodeKey(),
                        "Contained due to UNKNOWN/CONFLICTING/EXPIRED rule(s): " + String.join(", ", containedRuleKeys));
            } else if (!blockingFacts.isEmpty() && !node.canProceedIndependently()) {
                heldNodes.add(node.nodeKey());
                holdReasons.put(node.nodeKey(),
                        "Held pending confirmed critical fact(s): " + String.join(", ", blockingFacts));
            } else {
                runnableNodes.add(node.nodeKey());
            }
        }

        return new ContainmentDecision(heldNodes, runnableNodes, holdReasons);
    }

    public OutputSignature sanitizeOutputSignature(
            OutputSignature raw,
            Map<String, String> confirmedValues,
            Set<String> materiallyDivergentFactKeys,
            List<String> unsupportedFactKeys
    ) {
        return sanitizeOutputSignature(raw, confirmedValues, materiallyDivergentFactKeys,
                unsupportedFactKeys, List.of(), false);
    }

    public OutputSignature sanitizeOutputSignature(
            OutputSignature raw,
            Map<String, String> confirmedValues,
            Set<String> materiallyDivergentFactKeys,
            List<String> unsupportedFactKeys,
            List<String> containedRuleKeys,
            boolean packExpired
    ) {
        if (raw == null) {
            return null;
        }
        Map<String, String> sanitizedFields = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : raw.mockApplicationFields().entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (unsupportedFactKeys.contains(key)) {
                sanitizedFields.put(key, "STOPPED_UNSUPPORTED");
            } else if (materiallyDivergentFactKeys.contains(key) && !confirmedValues.containsKey(key)) {
                sanitizedFields.put(key, "HELD_PENDING_CONFIRMATION");
            } else {
                sanitizedFields.put(key, value);
            }
        }

        String action = raw.nextPermittedAction();
        if (packExpired || !unsupportedFactKeys.isEmpty()
                || (containedRuleKeys != null && !containedRuleKeys.isEmpty())) {
            action = "REFER_TO_HUMAN";
        } else if (!materiallyDivergentFactKeys.isEmpty()) {
            action = "ASK_MINIMUM_CLARIFICATION";
        }

        return new OutputSignature(
                raw.pathway(),
                raw.requiredInformation(),
                raw.documentChecklist(),
                sanitizedFields,
                action,
                raw.evaluatedDocuments(),
                raw.citations()
        );
    }
}
