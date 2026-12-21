package in.tekmaan.nagrik.journey;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * CounterfactualOutcomeEvaluator — JIG Component B (service-pack agnostic).
 *
 * Evaluates typed, declarative rules and document requirements strictly from the
 * active JourneySpecDefinition. Never relies on hardcoded scheme keys and never
 * fabricates outcomes when rules are UNKNOWN, CONFLICTING, EXPIRED, or UNSUPPORTED.
 */
@Component
public class CounterfactualOutcomeEvaluator {

    private final CriticalFactMapper factMapper;

    public CounterfactualOutcomeEvaluator(CriticalFactMapper factMapper) {
        this.factMapper = factMapper;
    }

    public record MaterialDifferenceReport(
            String factKey,
            boolean pathwayDiffers,
            boolean requiredInfoDiffers,
            boolean checklistDiffers,
            boolean applicationFieldsDiffer,
            boolean permittedActionDiffers,
            boolean hasMaterialDifference
    ) {}

    public record EvaluationSummary(
            List<ImpactEvaluationResult.ScenarioOutcome> scenarios,
            Set<String> materiallyDivergentFactKeys,
            List<MaterialDifferenceReport> differenceReports,
            List<String> containedRuleKeys
    ) {}

    public EvaluationSummary evaluateCounterfactuals(
            JourneySpecDefinition spec,
            Map<String, String> confirmedValues,
            List<String> unresolvedCriticalKeys,
            Map<String, JourneyImpactGateEngine.FactSnapshot> currentFacts
    ) {
        List<ImpactEvaluationResult.ScenarioOutcome> scenarios = new ArrayList<>();
        Set<String> materiallyDivergentFactKeys = new LinkedHashSet<>();
        List<MaterialDifferenceReport> reports = new ArrayList<>();

        // Detect non-ACTIVE rules that must be contained instead of evaluated into fabricated outcomes
        List<String> containedRuleKeys = collectContainedRuleKeys(spec);

        for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
            if (!def.critical() || !unresolvedCriticalKeys.contains(def.factKey())) {
                continue;
            }
            if (!factMapper.isFactApplicable(spec, def.factKey(), confirmedValues)) {
                continue;
            }

            JourneyImpactGateEngine.FactSnapshot snap = currentFacts.get(def.factKey());
            List<String> alternatives = resolveCandidateAlternatives(def, snap);
            if (alternatives.isEmpty()) {
                continue;
            }

            List<OutputSignature> candidateSignatures = new ArrayList<>();
            for (String alt : alternatives) {
                Map<String, String> hypothetical = new LinkedHashMap<>(confirmedValues);
                hypothetical.put(def.factKey(), alt.toUpperCase(Locale.ROOT));
                OutputSignature sig = computeSignature(spec, hypothetical);
                candidateSignatures.add(sig);
                scenarios.add(new ImpactEvaluationResult.ScenarioOutcome(
                        def.label() + " = " + alt,
                        def.factKey(),
                        alt,
                        sig
                ));
            }

            MaterialDifferenceReport report = compareSignatures(def.factKey(), candidateSignatures);
            reports.add(report);
            if (report.hasMaterialDifference()) {
                materiallyDivergentFactKeys.add(def.factKey());
            }
        }

        return new EvaluationSummary(scenarios, materiallyDivergentFactKeys, reports, containedRuleKeys);
    }

    public List<String> collectContainedRuleKeys(JourneySpecDefinition spec) {
        if (spec == null) {
            return List.of();
        }
        List<String> contained = new ArrayList<>();
        if (spec.rules() != null) {
            for (JourneySpecDefinition.RuleDefinition rule : spec.rules()) {
                if (rule.effectiveStatus() != JourneySpecDefinition.RuleStatus.ACTIVE) {
                    contained.add(rule.ruleKey());
                }
            }
        }
        if (spec.requiredDocuments() != null) {
            for (JourneySpecDefinition.DocumentRequirement doc : spec.requiredDocuments()) {
                if (doc.effectiveStatus() != JourneySpecDefinition.RuleStatus.ACTIVE) {
                    contained.add("doc:" + doc.documentKey());
                }
            }
        }
        return contained;
    }

    public MaterialDifferenceReport compareSignatures(String factKey, List<OutputSignature> signatures) {
        if (signatures == null || signatures.size() <= 1) {
            return new MaterialDifferenceReport(factKey, false, false, false, false, false, false);
        }

        OutputSignature baseline = signatures.getFirst();
        boolean pathwayDiffers = false;
        boolean requiredInfoDiffers = false;
        boolean checklistDiffers = false;
        boolean applicationFieldsDiffer = false;
        boolean permittedActionDiffers = false;

        for (int i = 1; i < signatures.size(); i++) {
            OutputSignature candidate = signatures.get(i);
            if (!Objects.equals(baseline.pathway(), candidate.pathway())) {
                pathwayDiffers = true;
            }
            if (!Objects.equals(baseline.requiredInformation(), candidate.requiredInformation())) {
                requiredInfoDiffers = true;
            }
            if (!Objects.equals(baseline.documentChecklist(), candidate.documentChecklist())) {
                checklistDiffers = true;
            }
            if (!Objects.equals(baseline.mockApplicationFields(), candidate.mockApplicationFields())) {
                applicationFieldsDiffer = true;
            }
            if (!Objects.equals(baseline.nextPermittedAction(), candidate.nextPermittedAction())) {
                permittedActionDiffers = true;
            }
        }

        boolean anyDiff = pathwayDiffers || requiredInfoDiffers || checklistDiffers
                || applicationFieldsDiffer || permittedActionDiffers;

        return new MaterialDifferenceReport(
                factKey,
                pathwayDiffers,
                requiredInfoDiffers,
                checklistDiffers,
                applicationFieldsDiffer,
                permittedActionDiffers,
                anyDiff
        );
    }

    /**
     * Generic deterministic signature computation driven by the active JourneySpecDefinition.
     * Builds pathway, required info, document checklist (with explicit DocumentStatus),
     * mock fields, and full SourceCitation traceability.
     */
    public OutputSignature computeSignature(JourneySpecDefinition spec, Map<String, String> facts) {
        Map<String, String> safeFacts = facts != null ? facts : Map.of();

        // Build source index for citation resolution
        Map<String, JourneySpecDefinition.SourceDefinition> sourceIndex = new LinkedHashMap<>();
        if (spec != null && spec.sources() != null) {
            for (JourneySpecDefinition.SourceDefinition src : spec.sources()) {
                sourceIndex.put(src.sourceId(), src);
            }
        }

        List<String> requiredInfo = new ArrayList<>();
        Set<String> checklist = new LinkedHashSet<>();
        Map<String, String> mockFields = new LinkedHashMap<>();
        List<JourneySpecDefinition.EvaluatedDocument> evaluatedDocs = new ArrayList<>();
        List<JourneySpecDefinition.SourceCitation> citations = new ArrayList<>();
        Set<String> seenCitations = new LinkedHashSet<>();

        // 1. Populate mock fields & pathway segments from the active spec's facts
        List<String> pathwayParts = new ArrayList<>();
        boolean hasUnresolvedApplicableCritical = false;

        if (spec != null && spec.facts() != null) {
            for (JourneySpecDefinition.FactDefinition def : spec.facts()) {
                boolean applicable = factMapper.isFactApplicable(spec, def.factKey(), safeFacts);
                if (!applicable) {
                    continue;
                }
                String val = safeFacts.get(def.factKey());
                if (def.critical()) {
                    String display = (val != null && !val.isBlank()) ? val : ("UNRESOLVED_" + def.factKey().toUpperCase(Locale.ROOT));
                    mockFields.put(def.factKey(), display);
                    pathwayParts.add(display);
                    if (val == null || val.isBlank()) {
                        hasUnresolvedApplicableCritical = true;
                    }
                } else {
                    mockFields.put(def.factKey(), (val != null && !val.isBlank()) ? val : "PENDING");
                }
                addCitation(citations, seenCitations, sourceIndex, def.sourceId(), def.sourceReference(), "fact:" + def.factKey());
            }
        } else {
            // Minimal fallback strictly for callers supplying null spec in isolated unit tests
            for (Map.Entry<String, String> e : safeFacts.entrySet()) {
                mockFields.put(e.getKey(), e.getValue());
                pathwayParts.add(e.getValue());
            }
        }

        String pathway = pathwayParts.isEmpty() ? "UNRESOLVED_PATHWAY" : String.join(" :: ", pathwayParts);

        // 2. Evaluate declarative ACTIVE rules (skip UNKNOWN/CONFLICTING/EXPIRED/UNSUPPORTED — never fabricate!)
        boolean hasContainedRule = false;
        if (spec != null && spec.rules() != null) {
            for (JourneySpecDefinition.RuleDefinition rule : spec.rules()) {
                if (rule.effectiveStatus() != JourneySpecDefinition.RuleStatus.ACTIVE) {
                    hasContainedRule = true;
                    addCitation(citations, seenCitations, sourceIndex, rule.sourceId(), rule.sourceReference(),
                            "rule:" + rule.ruleKey() + ":" + rule.effectiveStatus().name());
                    continue;
                }
                if (matchesAll(rule.whenFactsMatch(), safeFacts)) {
                    if (rule.addRequiredInformation() != null) {
                        for (String info : rule.addRequiredInformation()) {
                            if (!requiredInfo.contains(info)) {
                                requiredInfo.add(info);
                            }
                        }
                    }
                    if (rule.addDocuments() != null) {
                        checklist.addAll(rule.addDocuments());
                    }
                    if (rule.addMockFields() != null) {
                        mockFields.putAll(rule.addMockFields());
                    }
                    addCitation(citations, seenCitations, sourceIndex, rule.sourceId(), rule.sourceReference(), "rule:" + rule.ruleKey());
                }
            }
        }

        // 3. Evaluate DocumentRequirements with explicit 6-state DocumentStatus
        if (spec != null && spec.requiredDocuments() != null) {
            for (JourneySpecDefinition.DocumentRequirement doc : spec.requiredDocuments()) {
                JourneySpecDefinition.SourceCitation docCit = buildCitation(
                        sourceIndex, doc.sourceId(), doc.sourceReference(), "doc:" + doc.documentKey());
                if (docCit != null && seenCitations.add(docCit.associatedId() + "|" + docCit.sourceId() + "|" + docCit.sectionRef())) {
                    citations.add(docCit);
                }

                JourneySpecDefinition.DocumentStatus docStatus = JourneySpecDefinition.DocumentStatus.UNKNOWN;
                String reason = "";
                if (doc.effectiveStatus() == JourneySpecDefinition.RuleStatus.UNKNOWN) {
                    docStatus = JourneySpecDefinition.DocumentStatus.UNKNOWN;
                    reason = "Document requirement rule is UNKNOWN and awaiting primary source verification.";
                    hasContainedRule = true;
                } else if (doc.effectiveStatus() != JourneySpecDefinition.RuleStatus.ACTIVE) {
                    docStatus = JourneySpecDefinition.DocumentStatus.BLOCKED_PENDING_HUMAN_VERIFICATION;
                    reason = "Document requirement rule is " + doc.effectiveStatus() + "; human verification required.";
                    hasContainedRule = true;
                } else {
                    ConditionEval cond = evaluateCondition(doc.appliesWhen(), safeFacts);
                    switch (cond) {
                        case MATCHED -> {
                            docStatus = doc.mandatory()
                                    ? JourneySpecDefinition.DocumentStatus.REQUIRED
                                    : JourneySpecDefinition.DocumentStatus.CONDITIONAL;
                            reason = doc.mandatory()
                                    ? "All applicability conditions satisfied (mandatory document)."
                                    : "All applicability conditions satisfied (conditional/optional document).";
                            checklist.add(doc.title());
                        }
                        case NOT_MATCHED -> {
                            docStatus = JourneySpecDefinition.DocumentStatus.NOT_APPLICABLE;
                            reason = "Confirmed citizen facts do not match this document's conditions.";
                        }
                        case UNRESOLVED -> {
                            // CRITICAL SAFETY RULE: Never silently mark unresolved conditional docs NOT_APPLICABLE!
                            docStatus = JourneySpecDefinition.DocumentStatus.NEEDS_CLARIFICATION;
                            reason = "Conditional applicability cannot be determined until referenced critical fact(s) are confirmed.";
                        }
                    }
                }

                evaluatedDocs.add(new JourneySpecDefinition.EvaluatedDocument(
                        doc.documentKey(),
                        doc.title(),
                        docStatus,
                        reason,
                        doc.sourceReference(),
                        docCit
                ));
            }
        }

        String nextAction;
        if (hasContainedRule) {
            nextAction = "REFER_TO_HUMAN";
        } else if (hasUnresolvedApplicableCritical) {
            nextAction = "ASK_MINIMUM_CLARIFICATION";
        } else {
            nextAction = "PREPARE_MOCK_CASE_FILE";
        }

        return new OutputSignature(
                pathway,
                requiredInfo,
                new ArrayList<>(checklist),
                mockFields,
                nextAction,
                evaluatedDocs,
                citations
        );
    }

    private enum ConditionEval { MATCHED, NOT_MATCHED, UNRESOLVED }

    private ConditionEval evaluateCondition(Map<String, String> conditions, Map<String, String> facts) {
        if (conditions == null || conditions.isEmpty()) {
            return ConditionEval.MATCHED;
        }
        boolean anyUnresolved = false;
        for (Map.Entry<String, String> entry : conditions.entrySet()) {
            String actual = facts.get(entry.getKey());
            if (actual == null || actual.isBlank()) {
                anyUnresolved = true;
            } else if (!actual.equalsIgnoreCase(entry.getValue())) {
                return ConditionEval.NOT_MATCHED;
            }
        }
        return anyUnresolved ? ConditionEval.UNRESOLVED : ConditionEval.MATCHED;
    }

    private boolean matchesAll(Map<String, String> conditions, Map<String, String> facts) {
        return evaluateCondition(conditions, facts) == ConditionEval.MATCHED;
    }

    private void addCitation(
            List<JourneySpecDefinition.SourceCitation> out,
            Set<String> seen,
            Map<String, JourneySpecDefinition.SourceDefinition> sourceIndex,
            String sourceId,
            String sectionRef,
            String associatedId
    ) {
        JourneySpecDefinition.SourceCitation c = buildCitation(sourceIndex, sourceId, sectionRef, associatedId);
        if (c != null && seen.add(c.associatedId() + "|" + c.sourceId() + "|" + c.sectionRef())) {
            out.add(c);
        }
    }

    private JourneySpecDefinition.SourceCitation buildCitation(
            Map<String, JourneySpecDefinition.SourceDefinition> sourceIndex,
            String sourceId,
            String sectionRef,
            String associatedId
    ) {
        JourneySpecDefinition.SourceDefinition src = (sourceId != null) ? sourceIndex.get(sourceId) : null;
        if (src == null && (sectionRef == null || sectionRef.isBlank())) {
            return null;
        }
        return new JourneySpecDefinition.SourceCitation(
                src != null ? src.sourceId() : sourceId,
                src != null ? src.url() : null,
                src != null ? src.title() : null,
                sectionRef != null ? sectionRef : (src != null ? src.sectionRef() : null),
                src != null ? src.excerpt() : null,
                src != null ? src.verifiedAt() : null,
                associatedId
        );
    }

    private List<String> resolveCandidateAlternatives(
            JourneySpecDefinition.FactDefinition def,
            JourneyImpactGateEngine.FactSnapshot snap
    ) {
        if (snap != null && snap.candidateValues() != null && snap.candidateValues().size() >= 2) {
            return snap.candidateValues();
        }
        return def.allowedValues() != null ? def.allowedValues() : List.of();
    }
}
