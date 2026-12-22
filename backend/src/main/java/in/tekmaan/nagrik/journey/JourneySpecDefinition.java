package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.facts.FactValueType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Canonical, immutable, versioned service-journey specification evaluated
 * deterministically by the Journey-Impact Gate (JIG).
 *
 * Uses strictly typed, allowlisted declarative conditions (no SpEL, JS, or
 * arbitrary executable expressions).
 */
public record JourneySpecDefinition(
        String journeyKey,
        String version,
        String title,
        boolean syntheticFixture,
        String fixtureNotice,
        String jurisdiction,
        String department,
        String academicYear,
        String journeyType,
        PublicationStatus publicationStatus,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        LocalDate lastVerifiedAt,
        String previousVersionId,
        List<SourceDefinition> sources,
        List<FactDefinition> facts,
        List<WorkflowNodeDefinition> workflowNodes,
        List<RuleDefinition> rules,
        List<DocumentRequirement> requiredDocuments,
        List<String> sourceReferences,
        List<String> permittedNextActions,
        List<String> unsupportedConditions,
        List<String> discoveryIntents,
        List<String> benefits,
        List<String> intendedBeneficiaries,
        String applicationProcedure,
        List<String> officialApplicationLinks,
        List<String> benefitSourceIds,
        List<String> intendedBeneficiarySourceIds,
        List<String> applicationProcedureSourceIds,
        List<String> officialApplicationLinkSourceIds,
        String sourceManifestPath
) {
    public enum PublicationStatus {
        DRAFT,
        VALIDATED,
        PUBLISHED,
        ARCHIVED
    }

    public enum RuleStatus {
        ACTIVE,
        UNKNOWN,
        CONFLICTING,
        EXPIRED,
        UNSUPPORTED
    }

    public enum DocumentStatus {
        REQUIRED,
        CONDITIONAL,
        NOT_APPLICABLE,
        NEEDS_CLARIFICATION,
        UNKNOWN,
        BLOCKED_PENDING_HUMAN_VERIFICATION
    }

    public record SourceDefinition(
            String sourceId,
            String title,
            String url,
            String sectionRef,
            String excerpt,
            String verifiedAt
    ) {}

    public record SourceCitation(
            String sourceId,
            String sourceUrl,
            String sourceTitle,
            String sectionRef,
            String excerpt,
            String verifiedAt,
            String associatedId
    ) {}

    public record EvaluatedDocument(
            String documentKey,
            String title,
            DocumentStatus status,
            String reason,
            String sourceReference,
            SourceCitation citation
    ) {}

    /**
     * Backward-compatible constructor for concise spec definitions in tests.
     */
    public JourneySpecDefinition(
            String journeyKey,
            String title,
            boolean syntheticFixture,
            List<FactDefinition> facts,
            List<WorkflowNodeDefinition> workflowNodes
    ) {
        this(
                journeyKey, "0.1.0-dev", title, syntheticFixture,
                syntheticFixture ? "DEVELOPMENT ONLY — synthetic fixture, not an EY-approved service pack." : "",
                null, null, null, "OTHER", PublicationStatus.VALIDATED,
                null, null, null, null, List.of(),
                facts, workflowNodes, List.of(), List.of(), List.of(),
                List.of("ASK_MINIMUM_CLARIFICATION", "PREPARE_MOCK_CASE_FILE", "REFER_TO_HUMAN"),
                List.of()
        );
    }

    /**
     * Backward-compatible constructor matching the Phase 2 12-argument signature.
     */
    public JourneySpecDefinition(
            String journeyKey,
            String version,
            String title,
            boolean syntheticFixture,
            String fixtureNotice,
            List<FactDefinition> facts,
            List<WorkflowNodeDefinition> workflowNodes,
            List<RuleDefinition> rules,
            List<DocumentRequirement> requiredDocuments,
            List<String> sourceReferences,
            List<String> permittedNextActions,
            List<String> unsupportedConditions
    ) {
        this(
                journeyKey, version, title, syntheticFixture, fixtureNotice,
                syntheticFixture ? "DEVELOPMENT_ONLY" : null,
                syntheticFixture ? "TEAM TEKMAAN Synthetic Fixture" : null,
                null, "OTHER", PublicationStatus.PUBLISHED,
                null, null, null, null, List.of(),
                facts, workflowNodes, rules, requiredDocuments,
                sourceReferences, permittedNextActions, unsupportedConditions,
                List.of(), List.of(), List.of(), null, List.of(),
                List.of(), List.of(), List.of(), List.of(), null
        );
    }

    public JourneySpecDefinition(
            String journeyKey,
            String version,
            String title,
            boolean syntheticFixture,
            String fixtureNotice,
            String jurisdiction,
            String department,
            String academicYear,
            String journeyType,
            PublicationStatus publicationStatus,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            LocalDate lastVerifiedAt,
            String previousVersionId,
            List<SourceDefinition> sources,
            List<FactDefinition> facts,
            List<WorkflowNodeDefinition> workflowNodes,
            List<RuleDefinition> rules,
            List<DocumentRequirement> requiredDocuments,
            List<String> sourceReferences,
            List<String> permittedNextActions,
            List<String> unsupportedConditions,
            List<String> discoveryIntents,
            String sourceManifestPath
    ) {
        this(
                journeyKey, version, title, syntheticFixture, fixtureNotice,
                jurisdiction, department, academicYear, journeyType, publicationStatus,
                effectiveFrom, effectiveTo, lastVerifiedAt, previousVersionId,
                sources, facts, workflowNodes, rules, requiredDocuments,
                sourceReferences, permittedNextActions, unsupportedConditions,
                discoveryIntents, List.of(), List.of(), null, List.of(),
                List.of(), List.of(), List.of(), List.of(), sourceManifestPath
        );
    }

    public JourneySpecDefinition(
            String journeyKey,
            String version,
            String title,
            boolean syntheticFixture,
            String fixtureNotice,
            String jurisdiction,
            String department,
            String academicYear,
            String journeyType,
            PublicationStatus publicationStatus,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            LocalDate lastVerifiedAt,
            String previousVersionId,
            List<SourceDefinition> sources,
            List<FactDefinition> facts,
            List<WorkflowNodeDefinition> workflowNodes,
            List<RuleDefinition> rules,
            List<DocumentRequirement> requiredDocuments,
            List<String> sourceReferences,
            List<String> permittedNextActions,
            List<String> unsupportedConditions
    ) {
        this(
                journeyKey, version, title, syntheticFixture, fixtureNotice,
                jurisdiction, department, academicYear, journeyType, publicationStatus,
                effectiveFrom, effectiveTo, lastVerifiedAt, previousVersionId,
                sources, facts, workflowNodes, rules, requiredDocuments,
                sourceReferences, permittedNextActions, unsupportedConditions,
                List.of(), List.of(), List.of(), null, List.of(),
                List.of(), List.of(), List.of(), List.of(), null
        );
    }

    public List<FactDefinition> requiredFacts() {
        return facts == null ? List.of() : facts.stream().filter(FactDefinition::critical).toList();
    }

    public List<FactDefinition> optionalFacts() {
        return facts == null ? List.of() : facts.stream().filter(f -> !f.critical()).toList();
    }

    public boolean isExpired(LocalDate asOf) {
        return effectiveTo != null && asOf != null && asOf.isAfter(effectiveTo);
    }

    public boolean isNotYetEffective(LocalDate asOf) {
        return effectiveFrom != null && asOf != null && asOf.isBefore(effectiveFrom);
    }

    public record FactDefinition(
            String factKey,
            String label,
            FactValueType valueType,
            boolean critical,
            List<String> allowedValues,
            String sourceReference,
            String clarificationQuestion,
            String impactExplanation,
            List<String> dependsOnFacts,
            Map<String, String> applicableWhen,
            String sourceId
    ) {
        public FactDefinition(
                String factKey,
                String label,
                FactValueType valueType,
                boolean critical,
                List<String> allowedValues,
                String sourceReference,
                String clarificationQuestion,
                String impactExplanation
        ) {
            this(factKey, label, valueType, critical, allowedValues, sourceReference,
                    clarificationQuestion, impactExplanation, List.of(), Map.of(), null);
        }

        public FactDefinition(
                String factKey,
                String label,
                FactValueType valueType,
                boolean critical,
                List<String> allowedValues,
                String sourceReference,
                String clarificationQuestion,
                String impactExplanation,
                List<String> dependsOnFacts
        ) {
            this(factKey, label, valueType, critical, allowedValues, sourceReference,
                    clarificationQuestion, impactExplanation, dependsOnFacts, Map.of(), null);
        }

        public FactDefinition(
                String factKey,
                String label,
                FactValueType valueType,
                boolean critical,
                List<String> allowedValues,
                String sourceReference,
                String clarificationQuestion,
                String impactExplanation,
                List<String> dependsOnFacts,
                Map<String, String> applicableWhen
        ) {
            this(factKey, label, valueType, critical, allowedValues, sourceReference,
                    clarificationQuestion, impactExplanation, dependsOnFacts, applicableWhen, null);
        }
    }

    public record WorkflowNodeDefinition(
            String nodeKey,
            String title,
            String description,
            int sequenceOrder,
            List<String> dependsOnFacts,
            boolean canProceedIndependently
    ) {}

    public record RuleDefinition(
            String ruleKey,
            String description,
            Map<String, String> whenFactsMatch,
            List<String> addRequiredInformation,
            List<String> addDocuments,
            Map<String, String> addMockFields,
            String sourceReference,
            RuleStatus status,
            String sourceId
    ) {
        public RuleDefinition(
                String ruleKey,
                String description,
                Map<String, String> whenFactsMatch,
                List<String> addRequiredInformation,
                List<String> addDocuments,
                Map<String, String> addMockFields,
                String sourceReference
        ) {
            this(ruleKey, description, whenFactsMatch, addRequiredInformation, addDocuments,
                    addMockFields, sourceReference, RuleStatus.ACTIVE, null);
        }

        public RuleStatus effectiveStatus() {
            return status != null ? status : RuleStatus.ACTIVE;
        }
    }

    public record DocumentRequirement(
            String documentKey,
            String title,
            Map<String, String> appliesWhen,
            String sourceReference,
            boolean mandatory,
            String sourceId,
            RuleStatus ruleStatus
    ) {
        public DocumentRequirement(
                String documentKey,
                String title,
                Map<String, String> appliesWhen,
                String sourceReference
        ) {
            this(documentKey, title, appliesWhen, sourceReference, true, null, RuleStatus.ACTIVE);
        }

        public RuleStatus effectiveStatus() {
            return ruleStatus != null ? ruleStatus : RuleStatus.ACTIVE;
        }
    }
}
