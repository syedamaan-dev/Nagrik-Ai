package in.tekmaan.nagrik.facts;

import in.tekmaan.nagrik.journey.JourneySpecDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ConversationFactCatalog {

    public static final String REPORTED_INCOME_AMOUNT = "reported_income_amount";
    public static final String REPORTED_INCOME_PERIOD = "reported_income_period";

    private static final String CITIZEN_CONTEXT_REFERENCE =
            "Citizen-reported context only; not an official ePASS eligibility criterion.";

    private static final List<JourneySpecDefinition.FactDefinition> EPASS_CONTEXT_FACTS = List.of(
            new JourneySpecDefinition.FactDefinition(
                    REPORTED_INCOME_AMOUNT,
                    "Reported income amount (citizen-stated)",
                    FactValueType.NUMBER,
                    false,
                    List.of(),
                    CITIZEN_CONTEXT_REFERENCE,
                    null,
                    "Stored for conversation context only. It is not used to determine ePASS eligibility.",
                    List.of(),
                    Map.of(),
                    null
            ),
            new JourneySpecDefinition.FactDefinition(
                    REPORTED_INCOME_PERIOD,
                    "Reported income period",
                    FactValueType.ENUM,
                    false,
                    List.of("MONTHLY", "ANNUAL"),
                    CITIZEN_CONTEXT_REFERENCE,
                    "Is this income monthly or annual?",
                    "The reported period is not an official eligibility rule; ePASS income limits remain unverified.",
                    List.of(),
                    Map.of(),
                    null
            )
    );

    private ConversationFactCatalog() {}

    public static boolean appliesTo(JourneySpecDefinition spec) {
        return spec != null
                && spec.facts() != null
                && spec.facts().stream().anyMatch(fact -> "income_cert_after_cutoff".equals(fact.factKey()));
    }

    public static List<JourneySpecDefinition.FactDefinition> forSpec(JourneySpecDefinition spec) {
        return appliesTo(spec) ? EPASS_CONTEXT_FACTS : List.of();
    }

    public static boolean isSupplementalFact(String factKey) {
        return REPORTED_INCOME_AMOUNT.equals(factKey) || REPORTED_INCOME_PERIOD.equals(factKey);
    }

    public static JourneySpecDefinition withSupplementalFacts(JourneySpecDefinition spec) {
        List<JourneySpecDefinition.FactDefinition> supplemental = forSpec(spec);
        if (supplemental.isEmpty()) {
            return spec;
        }

        List<JourneySpecDefinition.FactDefinition> facts = new ArrayList<>(spec.facts());
        for (JourneySpecDefinition.FactDefinition fact : supplemental) {
            if (facts.stream().noneMatch(existing -> existing.factKey().equals(fact.factKey()))) {
                facts.add(fact);
            }
        }

        return new JourneySpecDefinition(
                spec.journeyKey(),
                spec.version(),
                spec.title(),
                spec.syntheticFixture(),
                spec.fixtureNotice(),
                spec.jurisdiction(),
                spec.department(),
                spec.academicYear(),
                spec.journeyType(),
                spec.publicationStatus(),
                spec.effectiveFrom(),
                spec.effectiveTo(),
                spec.lastVerifiedAt(),
                spec.previousVersionId(),
                spec.sources(),
                facts,
                spec.workflowNodes(),
                spec.rules(),
                spec.requiredDocuments(),
                spec.sourceReferences(),
                spec.permittedNextActions(),
                spec.unsupportedConditions()
        );
    }
}
