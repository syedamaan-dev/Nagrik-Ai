package in.tekmaan.nagrik.service;

import in.tekmaan.nagrik.discovery.SourceManifest;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ServiceNavigationEngineTest {

    private final ServiceNavigationEngine engine = new ServiceNavigationEngine();
    private final LocalDate asOf = LocalDate.of(2026, 12, 22);

    @Test
    void sourceBackedIncomeCertificateReturnsVerifiedFeeTimelineAndDocuments() {
        ServiceNavigationResult result = engine.navigate(
                definition(),
                manifest("LIVE_CHECKED_200"),
                asOf
        );

        assertEquals(ServiceNavigationStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertEquals("OFFICIAL_ELIGIBILITY_UNAVAILABLE", result.eligibilityStatus());
        assertEquals("OFFICIAL_PROCEDURE_UNAVAILABLE", result.applicationProcedureStatus());
        assertEquals("80", result.fee().amount());
        assertEquals("7", result.timeline().duration());
        assertEquals(2, result.mandatoryDocuments().size());
        assertTrue(result.conditionalDocuments().isEmpty());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("eligibility")));
    }

    @Test
    void missingSourceManifestPreventsVerifiedNavigation() {
        ServiceNavigationResult result = engine.navigate(
                definition(),
                null,
                asOf
        );

        assertEquals(ServiceNavigationStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("manifest")));
    }

    @Test
    void staleSourceManifestPreventsVerifiedNavigation() {
        SourceManifest stale = new SourceManifest(
                "1.0",
                "telangana-income-certificate",
                LocalDate.of(2026, 10, 1),
                manifest("LIVE_CHECKED_200").sources()
        );

        ServiceNavigationResult result = engine.navigate(
                definition(),
                stale,
                asOf
        );

        assertEquals(ServiceNavigationStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("older than 30 days")));
    }

    @Test
    void sourceWithoutLiveCheckStatusIsNotMarkedLiveVerified() {
        ServiceNavigationResult result = engine.navigate(
                definition(),
                manifest(null),
                asOf
        );

        assertEquals(ServiceNavigationStatus.OFFICIAL_VERIFICATION_REQUIRED, result.status());
        assertTrue(result.officialVerificationReasons().stream()
                .anyMatch(reason -> reason.contains("SOURCE_MANIFEST_STATUS_UNKNOWN")));
    }

    @Test
    void missingAndCandidateFactsAreSeparated() {
        CitizenFactEntity candidate = fact(
                "income_certificate_residence_status",
                "READY",
                FactState.CANDIDATE
        );

        ServiceNavigationResult result = engine.navigate(
                definition(),
                manifest("LIVE_CHECKED_200"),
                asOf,
                List.of(candidate)
        );

        assertEquals(List.of("income_certificate_residence_status"), result.candidateFacts());
        assertTrue(result.missingInformation().contains("income_certificate_residence_status"));
        assertTrue(result.missingInformation().contains("income_certificate_identity_proof_status"));
    }

    @Test
    void confirmedFactIsSeparatedFromMissingFacts() {
        CitizenFactEntity confirmed = fact(
                "income_certificate_residence_status",
                "READY",
                FactState.CONFIRMED
        );

        ServiceNavigationResult result = engine.navigate(
                definition(),
                manifest("LIVE_CHECKED_200"),
                asOf,
                List.of(confirmed)
        );

        assertEquals(List.of("income_certificate_residence_status"), result.confirmedFacts());
        assertTrue(result.missingInformation().contains("income_certificate_identity_proof_status"));
    }

    private ServiceNavigationDefinition definition() {
        return new ServiceNavigationDefinition(
                "telangana-income-certificate",
                "1.0.0",
                "Telangana Income Certificate",
                "STATE_TELANGANA",
                "Telangana Revenue Department / MeeSeva",
                "STANDALONE_SERVICE",
                "PUBLISHED",
                null,
                null,
                asOf,
                "datasets/telangana/income-certificate/source-manifest.json",
                "Official purpose",
                List.of(),
                "OFFICIAL_ELIGIBILITY_UNAVAILABLE",
                List.of(),
                List.of("Citizen Online Portal"),
                "OFFICIAL_PROCEDURE_UNAVAILABLE",
                null,
                List.of("https://meeseva.telangana.gov.in/CentralEseva/"),
                List.of(new ServiceNavigationDefinition.SourceDefinition(
                        "SRC-TG-MEESEVA-INCOME-806",
                        "MeeSeva Income Certificate",
                        "https://ts.meeseva.telangana.gov.in/meeseva/meesevaServiceDetails.htm",
                        "Service code 806",
                        "Official details",
                        "2026-12-22"
                )),
                List.of(
                        new ServiceNavigationDefinition.DocumentRequirement(
                                "application_form",
                                "Application Form",
                                "MANDATORY",
                                List.of(),
                                "MeeSeva service code 806",
                                "SRC-TG-MEESEVA-INCOME-806"
                        ),
                        new ServiceNavigationDefinition.DocumentRequirement(
                                "identity_proof",
                                "Identity proof",
                                "ALTERNATIVE_REQUIRED",
                                List.of("Ration Card", "Aadhaar Card", "EPIC Card"),
                                "MeeSeva service code 806",
                                "SRC-TG-MEESEVA-INCOME-806"
                        )
                ),
                List.of(),
                new ServiceNavigationDefinition.FeeDefinition(
                        "VERIFIED_OFFICIAL",
                        "80",
                        "INR",
                        "USER_CHARGE",
                        "MeeSeva service code 806",
                        "SRC-TG-MEESEVA-INCOME-806"
                ),
                new ServiceNavigationDefinition.TimelineDefinition(
                        "VERIFIED_OFFICIAL",
                        "7",
                        "WORKING_DAYS",
                        "MeeSeva service code 806",
                        "SRC-TG-MEESEVA-INCOME-806"
                ),
                List.of("INCOME_CERTIFICATE"),
                List.of(
                        "income_certificate_residence_status",
                        "income_certificate_identity_proof_status"
                ),
                List.of("OPEN_OFFICIAL_MEESEVA_PORTAL"),
                List.of()
        );
    }

    private SourceManifest manifest(String liveCheckStatus) {
        return new SourceManifest(
                "1.0",
                "telangana-income-certificate",
                asOf,
                List.of(new SourceManifest.SourceManifestEntry(
                        "SRC-TG-MEESEVA-INCOME-806",
                        "https://ts.meeseva.telangana.gov.in/meeseva/meesevaServiceDetails.htm",
                        "MeeSeva Income Certificate",
                        200,
                        "VERIFIED_PRIMARY",
                        "OFFICIAL_PRIMARY_PORTAL",
                        "2026-12-22",
                        "POST",
                        liveCheckStatus,
                        "POST",
                        java.util.Map.of("meesevaServDtlsCode", "806")
                ))
        );
    }

    private CitizenFactEntity fact(String key, String value, FactState state) {
        CitizenFactEntity fact = new CitizenFactEntity();
        fact.setFactKey(key);
        fact.setFactValue(value);
        fact.setState(state);
        return fact;
    }
}
