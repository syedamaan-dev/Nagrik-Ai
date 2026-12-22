package in.tekmaan.nagrik.discovery;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.FactValueType;
import in.tekmaan.nagrik.journey.JourneySpecDefinition;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SchemeDiscoveryEngineTest {

    private final SchemeDiscoveryEngine engine = new SchemeDiscoveryEngine();
    private final LocalDate asOf = LocalDate.of(2026, 12, 22);

    @Test
    void confirmedFactMatchesButHistoricalManifestPreventsPotentialMatch() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CONFIRMED)),
                asOf,
                manifest()
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertEquals(List.of("applicant_category=SC"), result.matchingFacts());
        assertTrue(result.candidateFacts().isEmpty());
        assertTrue(result.missingInformation().contains("bank_account_ready"));
        assertTrue(result.benefits().isEmpty());
        assertTrue(result.intendedBeneficiaries().isEmpty());
        assertNull(result.applicationProcedure());
        assertTrue(result.officialApplicationLinks().isEmpty());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("live accessibility")));
    }

    @Test
    void candidateFactIsSeparatedAndReportedAsMissingInformation() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CANDIDATE)),
                asOf,
                manifest()
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertEquals(List.of("applicant_category"), result.candidateFacts());
        assertTrue(result.missingInformation().contains("applicant_category"));
        assertTrue(result.matchingFacts().isEmpty());
    }

    @Test
    void absentCriticalFactIsReportedAsMissingInformation() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(spec, List.of(), asOf, manifest());

        assertTrue(result.missingInformation().contains("applicant_category"));
        assertTrue(result.missingInformation().contains("bank_account_ready"));
    }

    @Test
    void confirmedFactOutsideAllowedCriteriaIsNotMatched() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "OTHER", FactState.CONFIRMED)),
                asOf,
                manifest()
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertEquals(List.of("applicant_category=OTHER"), result.criteriaNotMatched());
    }

    @Test
    void unsupportedCriteriaTriggerOfficialVerificationRequired() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.UNKNOWN,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CONFIRMED)),
                asOf,
                manifest()
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("UNKNOWN")));
    }

    @Test
    void conflictingFactStateTriggersOfficialVerificationRequired() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CONFLICTING)),
                asOf,
                manifest()
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("CONFLICTING")));
    }

    @Test
    void staleSourceManifestPreventsPotentialMatch() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );
        SourceManifest staleManifest = new SourceManifest(
                "1.0",
                "test-scheme",
                LocalDate.of(2026, 10, 1),
                manifest().sources()
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CONFIRMED)),
                asOf,
                staleManifest
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("older than 30 days")));
    }

    @Test
    void manifestCaptured404IsReportedAsUnavailable() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );
        SourceManifest unavailableManifest = new SourceManifest(
                "1.0",
                "test-scheme",
                asOf,
                List.of(new SourceManifest.SourceManifestEntry(
                        "SRC-TEST",
                        "https://telangana.gov.in/scheme",
                        "Official test source",
                        404,
                        "BLOCKED_HTTP_404",
                        "OFFICIAL_PRIMARY_PORTAL",
                        null,
                        null,
                        null,
                        null,
                        null
                ))
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CONFIRMED)),
                asOf,
                unavailableManifest
        );

        assertEquals(SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("MANIFEST_CAPTURED_404")));
    }

    @Test
    void conditionalRuleIsSkippedWhenItsFactsDoNotMatch() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.UNKNOWN,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "ST", FactState.CONFIRMED)),
                asOf,
                manifest()
        );

        assertFalse(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("rule_test")));
    }

    @Test
    void conditionalFactIsSkippedWhenApplicableWhenDoesNotMatch() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(
                        fact("applicant_category", "ST", FactState.CONFIRMED),
                        fact("bank_account_ready", "YES", FactState.CONFIRMED)
                ),
                asOf,
                manifest()
        );

        assertFalse(result.missingInformation().contains("bank_account_ready"));
        assertFalse(result.matchingFacts().contains("bank_account_ready=YES"));
        assertTrue(result.conditionalDocuments().stream()
                .anyMatch(document -> "NOT_APPLICABLE".equals(document.applicabilityStatus())));
    }

    @Test
    void conditionalFactIsMissingWhenItsDependencyIsUnconfirmed() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CANDIDATE)),
                asOf,
                manifest()
        );

        assertTrue(result.missingInformation().contains("applicant_category"));
        assertTrue(result.missingInformation().contains("bank_account_ready"));
    }

    @Test
    void documentsAreSeparatedWithConditionsAndSourceReferences() {
        JourneySpecDefinition spec = spec(
                JourneySpecDefinition.RuleStatus.ACTIVE,
                "SC",
                "https://telangana.gov.in/scheme",
                "2026-12-21"
        );

        SchemeDiscoveryResult result = engine.discover(
                spec,
                List.of(fact("applicant_category", "SC", FactState.CONFIRMED)),
                asOf,
                manifest()
        );

        assertEquals(1, result.mandatoryDocuments().size());
        assertEquals(1, result.conditionalDocuments().size());
        assertEquals("SRC-TEST", result.mandatoryDocuments().getFirst().sourceId());
        assertEquals("SRC-TEST", result.conditionalDocuments().getFirst().sourceId());
        assertEquals(Map.of("applicant_category", "SC"),
                result.conditionalDocuments().getFirst().conditions());
    }

    private JourneySpecDefinition spec(
            JourneySpecDefinition.RuleStatus ruleStatus,
            String allowedValue,
            String sourceUrl,
            String verifiedAt
    ) {
        JourneySpecDefinition.SourceDefinition source =
                new JourneySpecDefinition.SourceDefinition(
                        "SRC-TEST",
                        "Official test source",
                        sourceUrl,
                        "Criteria",
                        "Official source excerpt.",
                        verifiedAt
                );
        JourneySpecDefinition.FactDefinition fact =
                new JourneySpecDefinition.FactDefinition(
                        "applicant_category",
                        "Applicant category",
                        FactValueType.ENUM,
                        true,
                        List.of(allowedValue),
                        "SRC-TEST",
                        "Which category applies?",
                        "Used to compare the available criterion.",
                        List.of(),
                        Map.of(),
                        "SRC-TEST"
                );
        JourneySpecDefinition.FactDefinition conditionalFact =
                new JourneySpecDefinition.FactDefinition(
                        "bank_account_ready",
                        "Bank account ready",
                        FactValueType.ENUM,
                        true,
                        List.of("YES"),
                        "SRC-TEST",
                        "Is the bank account ready?",
                        "Conditional comparison.",
                        List.of("applicant_category"),
                        Map.of("applicant_category", "SC"),
                        "SRC-TEST"
                );
        JourneySpecDefinition.RuleDefinition rule =
                new JourneySpecDefinition.RuleDefinition(
                        "rule_test",
                        "Test criterion",
                        Map.of("applicant_category", "SC"),
                        List.of(),
                        List.of(),
                        Map.of(),
                        "SRC-TEST",
                        ruleStatus,
                        "SRC-TEST"
                );
        JourneySpecDefinition.DocumentRequirement mandatory =
                new JourneySpecDefinition.DocumentRequirement(
                        "mandatory_doc",
                        "Mandatory document",
                        Map.of(),
                        "SRC-TEST",
                        true,
                        "SRC-TEST",
                        JourneySpecDefinition.RuleStatus.ACTIVE
                );
        JourneySpecDefinition.DocumentRequirement conditional =
                new JourneySpecDefinition.DocumentRequirement(
                        "conditional_doc",
                        "Conditional document",
                        Map.of("applicant_category", "SC"),
                        "SRC-TEST",
                        false,
                        "SRC-TEST",
                        JourneySpecDefinition.RuleStatus.ACTIVE
                );
        return new JourneySpecDefinition(
                "test-scheme",
                "1.0.0",
                "Test Scheme",
                false,
                "",
                "STATE_TELANGANA",
                "Test Department",
                "2026-27",
                "OTHER",
                JourneySpecDefinition.PublicationStatus.PUBLISHED,
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2026, 12, 21),
                null,
                List.of(source),
                List.of(fact, conditionalFact),
                List.of(new JourneySpecDefinition.WorkflowNodeDefinition(
                        "intake", "Intake", "Intake", 1, List.of(), true)),
                List.of(rule),
                List.of(mandatory, conditional),
                List.of("SRC-TEST"),
                List.of("REFER_TO_HUMAN"),
                List.of(),
                List.of("SCHOLARSHIP"),
                "datasets/test/source-manifest.json"
        );
    }

    private CitizenFactEntity fact(String key, String value, FactState state) {
        CitizenFactEntity fact = new CitizenFactEntity();
        fact.setFactKey(key);
        fact.setFactValue(value);
        fact.setState(state);
        return fact;
    }

    private SourceManifest manifest() {
        return new SourceManifest(
                "1.0",
                "test-scheme",
                asOf,
                List.of(new SourceManifest.SourceManifestEntry(
                        "SRC-TEST",
                        "https://telangana.gov.in/scheme",
                        "Official test source",
                        200,
                        "VERIFIED_PRIMARY",
                        "OFFICIAL_PRIMARY_PORTAL",
                        null,
                        null,
                        null,
                        null,
                        null
                ))
        );
    }
}
