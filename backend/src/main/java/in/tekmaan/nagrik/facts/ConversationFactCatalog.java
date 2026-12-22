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

    private static final List<JourneySpecDefinition.FactDefinition> GENERIC_CONTEXT_FACTS = List.of(
            new JourneySpecDefinition.FactDefinition(
                    REPORTED_INCOME_AMOUNT,
                    "Reported income amount (citizen-stated)",
                    FactValueType.NUMBER,
                    false,
                    List.of(),
                    "Citizen-reported context only.",
                    null,
                    "Stored for conversation context only.",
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
                    "Citizen-reported context only.",
                    "Is this income monthly or annual?",
                    "The reported period is not an official eligibility rule.",
                    List.of(),
                    Map.of(),
                    null
            ),
            genericNeedFact("citizen_need_financial_assistance", "Financial assistance need"),
            genericNeedFact("citizen_need_income_certificate", "Income certificate need"),
            genericNeedFact("citizen_need_scholarship", "Scholarship need"),
            genericNeedFact("citizen_need_unknown", "Unsupported citizen need"),
            genericServiceFact("income_certificate_residence_status", "Telangana residence status"),
            genericServiceFact("income_certificate_identity_proof_status", "Identity proof status"),
            genericServiceFact("income_certificate_income_proof_status", "Income proof status"),
            genericServiceFact("income_certificate_application_form_status", "Application form status"),
            genericServiceFact("income_certificate_photo_status", "Passport photo status"),
            new JourneySpecDefinition.FactDefinition(
                    "education_context",
                    "Education context",
                    FactValueType.ENUM,
                    false,
                    List.of("COLLEGE", "OTHER", "UNCLEAR"),
                    "Citizen-reported context only.",
                    null,
                    "Stored for conversation context only.",
                    List.of(),
                    Map.of(),
                    null
            ),
            new JourneySpecDefinition.FactDefinition(
                    "active_citizen_need",
                    "Active citizen need",
                    FactValueType.ENUM,
                    false,
                    List.of("FINANCIAL_ASSISTANCE", "INCOME_CERTIFICATE", "SCHOLARSHIP"),
                    "Citizen-confirmed request priority.",
                    null,
                    "Controls which related need is explored first.",
                    List.of(),
                    Map.of(),
                    null
            )
    );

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

    public static List<JourneySpecDefinition.FactDefinition> genericContextFacts() {
        return GENERIC_CONTEXT_FACTS;
    }

    public static List<String> incomeCertificateFactKeys() {
        return List.of(
                "income_certificate_residence_status",
                "income_certificate_identity_proof_status",
                "income_certificate_income_proof_status",
                "income_certificate_application_form_status",
                "income_certificate_photo_status"
        );
    }

    public static JourneySpecDefinition.FactDefinition findGenericFactDefinition(String factKey) {
        return GENERIC_CONTEXT_FACTS.stream()
                .filter(fact -> fact.factKey().equals(factKey))
                .findFirst()
                .orElse(null);
    }

    public static boolean isSupplementalFact(String factKey) {
        return REPORTED_INCOME_AMOUNT.equals(factKey) || REPORTED_INCOME_PERIOD.equals(factKey);
    }

    public static JourneySpecDefinition withSupplementalFacts(JourneySpecDefinition spec) {
        List<JourneySpecDefinition.FactDefinition> supplemental = new ArrayList<>(GENERIC_CONTEXT_FACTS);
        supplemental.addAll(forSpec(spec));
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

    private static JourneySpecDefinition.FactDefinition genericNeedFact(String key, String label) {
        return new JourneySpecDefinition.FactDefinition(
                key,
                label,
                FactValueType.ENUM,
                false,
                List.of("YES", "UNCLEAR"),
                "Citizen-reported context only.",
                null,
                "Stored for conversation context only.",
                List.of(),
                Map.of(),
                null
        );
    }

    private static JourneySpecDefinition.FactDefinition genericServiceFact(String key, String label) {
        return new JourneySpecDefinition.FactDefinition(
                key,
                label,
                FactValueType.ENUM,
                false,
                List.of("READY", "MISSING", "UNCLEAR"),
                "Citizen-reported context only.",
                null,
                "Stored for conversation context only.",
                List.of(),
                Map.of(),
                null
        );
    }
}
