package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.FactValueType;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * CriticalFactMapper — JIG Component A (service-pack agnostic).
 *
 * Responsibilities:
 * - Defines required/critical facts from the active JourneySpecDefinition.
 * - Validates fact types and allowed values.
 * - Resolves workflow node dependencies and reverse fact-to-node mappings.
 * - Associates facts with authoritative source references.
 * - Evaluates generic fact applicability from FactDefinition.applicableWhen()
 *   with ZERO hardcoded service-specific keys.
 * - Validates explicit fact state transitions.
 */
@Component
public class CriticalFactMapper {

    public record ValidationResult(boolean valid, String reason) {
        public static ValidationResult ok() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult invalid(String reason) {
            return new ValidationResult(false, reason);
        }
    }

    public List<JourneySpecDefinition.FactDefinition> getRequiredFacts(JourneySpecDefinition spec) {
        return spec.facts().stream()
                .filter(JourneySpecDefinition.FactDefinition::critical)
                .toList();
    }

    public List<JourneySpecDefinition.FactDefinition> getOptionalFacts(JourneySpecDefinition spec) {
        return spec.facts().stream()
                .filter(f -> !f.critical())
                .toList();
    }

    public Map<String, String> getSourceReferenceMap(JourneySpecDefinition spec) {
        Map<String, String> map = new LinkedHashMap<>();
        for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
            map.put(def.factKey(), def.sourceReference() != null ? def.sourceReference() : "UNSPECIFIED");
        }
        return map;
    }

    public Map<String, List<String>> getWorkflowDependenciesByFact(JourneySpecDefinition spec) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
            List<String> dependents = spec.workflowNodes().stream()
                    .filter(node -> node.dependsOnFacts().contains(def.factKey()))
                    .map(JourneySpecDefinition.WorkflowNodeDefinition::nodeKey)
                    .toList();
            map.put(def.factKey(), dependents);
        }
        return map;
    }

    public Optional<JourneySpecDefinition.FactDefinition> findFactDefinition(JourneySpecDefinition spec, String factKey) {
        return spec.facts().stream()
                .filter(f -> f.factKey().equals(factKey))
                .findFirst();
    }

    public ValidationResult validateFactValue(JourneySpecDefinition.FactDefinition def, String rawValue) {
        if (def == null) {
            return ValidationResult.invalid("Unknown fact definition");
        }
        if (rawValue == null || rawValue.isBlank()) {
            return ValidationResult.invalid("Value must not be blank for fact: " + def.factKey());
        }
        String trimmed = rawValue.trim();

        return switch (def.valueType()) {
            case STRING -> ValidationResult.ok();
            case BOOLEAN -> {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                if ("true".equals(lower) || "false".equals(lower) || "yes".equals(lower) || "no".equals(lower)) {
                    yield ValidationResult.ok();
                }
                yield ValidationResult.invalid("Expected boolean value for fact: " + def.factKey());
            }
            case NUMBER -> {
                try {
                    Double.parseDouble(trimmed);
                    yield ValidationResult.ok();
                } catch (NumberFormatException e) {
                    yield ValidationResult.invalid("Expected numeric value for fact: " + def.factKey());
                }
            }
            case DATE -> {
                try {
                    LocalDate.parse(trimmed);
                    yield ValidationResult.ok();
                } catch (DateTimeParseException e) {
                    yield ValidationResult.invalid("Expected ISO date (YYYY-MM-DD) for fact: " + def.factKey());
                }
            }
            case ENUM -> {
                if (def.allowedValues() == null || def.allowedValues().isEmpty()) {
                    yield ValidationResult.ok();
                }
                boolean matches = def.allowedValues().stream()
                        .anyMatch(allowed -> allowed.equalsIgnoreCase(trimmed));
                if (matches) {
                    yield ValidationResult.ok();
                }
                yield ValidationResult.invalid(
                        "Value '" + trimmed + "' is not supported for fact '" + def.factKey()
                                + "'. Allowed values: " + def.allowedValues()
                );
            }
        };
    }

    public boolean isTransitionAllowed(FactState from, FactState to) {
        if (from == null || to == null) {
            return false;
        }
        if (from == to) {
            return true;
        }
        return switch (from) {
            case UNOBSERVED -> true;
            case CANDIDATE, UNCERTAIN, CONFLICTING -> to != FactState.UNOBSERVED;
            case CONFIRMED -> to == FactState.CONFLICTING
                    || to == FactState.UNCERTAIN
                    || to == FactState.NOT_APPLICABLE
                    || to == FactState.UNSUPPORTED;
            case NOT_APPLICABLE -> to == FactState.CANDIDATE
                    || to == FactState.CONFIRMED
                    || to == FactState.CONFLICTING
                    || to == FactState.UNSUPPORTED;
            case UNSUPPORTED -> to == FactState.CANDIDATE
                    || to == FactState.CONFIRMED
                    || to == FactState.NOT_APPLICABLE;
        };
    }

    /**
     * Generic applicability check driven strictly by FactDefinition.applicableWhen().
     * If a fact has no applicableWhen conditions, it is always applicable.
     * If any condition key is CONFIRMED with a DIFFERENT value than required, the fact
     * is NOT applicable. If condition keys are still unresolved, the fact stays applicable
     * so counterfactual evaluation can inspect it.
     */
    public boolean isFactApplicable(
            JourneySpecDefinition spec,
            String factKey,
            Map<String, String> confirmedValues
    ) {
        if (spec == null) {
            return true;
        }
        JourneySpecDefinition.FactDefinition def = findFactDefinition(spec, factKey).orElse(null);
        if (def == null || def.applicableWhen() == null || def.applicableWhen().isEmpty()) {
            return true;
        }
        for (Map.Entry<String, String> cond : def.applicableWhen().entrySet()) {
            String actual = confirmedValues.get(cond.getKey());
            if (actual != null && !actual.equalsIgnoreCase(cond.getValue())) {
                return false;
            }
        }
        return true;
    }

    public Map<String, ValidationResult> validateSnapshot(
            JourneySpecDefinition spec,
            Map<String, JourneyImpactGateEngine.FactSnapshot> snapshots
    ) {
        Map<String, ValidationResult> results = new LinkedHashMap<>();
        for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
            JourneyImpactGateEngine.FactSnapshot snap = snapshots.get(def.factKey());
            if (snap == null || snap.state() == FactState.UNOBSERVED
                    || snap.state() == FactState.NOT_APPLICABLE
                    || snap.value() == null || snap.value().isBlank()) {
                continue;
            }
            if (def.valueType() == FactValueType.ENUM && snap.state() == FactState.UNSUPPORTED) {
                results.put(def.factKey(), ValidationResult.invalid("Marked UNSUPPORTED: " + snap.value()));
                continue;
            }
            results.put(def.factKey(), validateFactValue(def, snap.value()));
        }
        return results;
    }
}
