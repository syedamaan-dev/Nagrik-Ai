package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.config.NagrikProperties;
import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.gemini.GeminiSemanticService;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * Deterministic tests proving the dynamic service-pack engine works generically
 * with ANY validated pack (zero hardcoded certificate keys), enforces versioning,
 * expiry, rollback, prod synthetic blocking, document status evaluation,
 * unknown/conflicting rule containment, citation propagation, and dynamic Gemini schemas.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ServicePackEngineTest {

    @Autowired
    private ServicePackLoaderService packLoader;

    @Autowired
    private ServicePackRepository packRepo;

    @Autowired
    private JourneyImpactGateEngine jigEngine;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String UNRELATED_LIBRARY_PACK_JSON = """
            {
              "journeyKey": "city-library-card-test",
              "version": "1.0.0-test",
              "title": "[TEST ONLY] City Library Card Pack",
              "syntheticFixture": true,
              "fixtureNotice": "DEVELOPMENT ONLY synthetic test pack",
              "jurisdiction": "MUNICIPAL_TEST",
              "department": "Test Library Dept",
              "academicYear": "2026-27",
              "journeyType": "FRESH",
              "publicationStatus": "PUBLISHED",
              "effectiveFrom": "2026-01-01",
              "effectiveTo": "2027-12-31",
              "lastVerifiedAt": "2026-12-01",
              "sources": [
                {
                  "sourceId": "SRC-LIB-01",
                  "title": "Test Library Charter",
                  "url": "https://example.test/library/charter",
                  "sectionRef": "§4.2",
                  "excerpt": "Synthetic excerpt for citation traceability testing.",
                  "verifiedAt": "2026-12-01"
                }
              ],
              "facts": [
                {
                  "factKey": "membership_tier",
                  "label": "Membership Tier",
                  "valueType": "ENUM",
                  "critical": true,
                  "allowedValues": ["STUDENT", "STANDARD"],
                  "sourceReference": "§4.2",
                  "clarificationQuestion": "Are you applying as a student or standard member?",
                  "impactExplanation": "Changes ID card and lending proof requirements.",
                  "dependsOnFacts": [],
                  "applicableWhen": {},
                  "sourceId": "SRC-LIB-01"
                },
                {
                  "factKey": "student_campus_code",
                  "label": "Student Campus Code",
                  "valueType": "ENUM",
                  "critical": true,
                  "allowedValues": ["MAIN_CAMPUS", "ANNEX"],
                  "sourceReference": "§4.2",
                  "clarificationQuestion": "Which campus are you enrolled in?",
                  "impactExplanation": "Determines annex verification note.",
                  "dependsOnFacts": ["membership_tier"],
                  "applicableWhen": { "membership_tier": "STUDENT" },
                  "sourceId": "SRC-LIB-01"
                }
              ],
              "workflowNodes": [
                { "nodeKey": "welcome_intake", "title": "Welcome", "description": "Independent", "sequenceOrder": 1, "dependsOnFacts": [], "canProceedIndependently": true },
                { "nodeKey": "card_issuance", "title": "Card Issuance", "description": "Dependent", "sequenceOrder": 2, "dependsOnFacts": ["membership_tier", "student_campus_code"], "canProceedIndependently": false }
              ],
              "rules": [
                {
                  "ruleKey": "rule_student_tier",
                  "description": "Student membership adds student verification",
                  "whenFactsMatch": { "membership_tier": "STUDENT" },
                  "addRequiredInformation": ["Enrollment year"],
                  "addDocuments": ["Student ID Card"],
                  "addMockFields": { "lending_quota": "10_BOOKS" },
                  "sourceReference": "§4.2",
                  "status": "ACTIVE",
                  "sourceId": "SRC-LIB-01"
                },
                {
                  "ruleKey": "rule_standard_tier",
                  "description": "Standard membership quota",
                  "whenFactsMatch": { "membership_tier": "STANDARD" },
                  "addRequiredInformation": [],
                  "addDocuments": ["Address Proof"],
                  "addMockFields": { "lending_quota": "4_BOOKS" },
                  "sourceReference": "§4.2",
                  "status": "ACTIVE",
                  "sourceId": "SRC-LIB-01"
                }
              ],
              "requiredDocuments": [
                {
                  "documentKey": "photo_id",
                  "title": "Photo ID",
                  "appliesWhen": {},
                  "sourceReference": "§4.2",
                  "mandatory": true,
                  "sourceId": "SRC-LIB-01",
                  "ruleStatus": "ACTIVE"
                },
                {
                  "documentKey": "student_id",
                  "title": "Student ID Card",
                  "appliesWhen": { "membership_tier": "STUDENT" },
                  "sourceReference": "§4.2",
                  "mandatory": false,
                  "sourceId": "SRC-LIB-01",
                  "ruleStatus": "ACTIVE"
                }
              ],
              "sourceReferences": ["§4.2"],
              "permittedNextActions": ["ASK_MINIMUM_CLARIFICATION", "PREPARE_MOCK_CASE_FILE", "REFER_TO_HUMAN"],
              "unsupportedConditions": []
            }
            """;

    @Test
    void loadsValidatesAndRunsCompletelyUnrelatedServicePackWithCitations() {
        ServicePackEntity saved = packLoader.saveValidatedPack("city-library-card-test", 1, UNRELATED_LIBRARY_PACK_JSON, true, null);
        assertNotNull(saved.getId());
        assertNotNull(saved.getChecksum());

        var loaded = packLoader.resolveActivePack("city-library-card-test", 1, LocalDate.of(2026, 12, 21));
        assertFalse(loaded.expired());

        // 1. Unresolved membership_tier => conditional doc is NEEDS_CLARIFICATION (never silently NOT_APPLICABLE!)
        ImpactEvaluationResult unresolved = jigEngine.evaluate(loaded.spec(), Map.of());
        assertEquals(ImpactEvaluationResult.DecisionStatus.CONTAINED_WITH_PARTIAL_PROGRESS, unresolved.decisionStatus());
        assertTrue(unresolved.runnableNodeKeys().contains("welcome_intake"));
        assertTrue(unresolved.heldNodeKeys().contains("card_issuance"));
        assertEquals("membership_tier", unresolved.minimumClarification().factKey());
        assertTrue(unresolved.resolvedSignature().evaluatedDocuments().stream()
                .anyMatch(d -> "photo_id".equals(d.documentKey()) && d.status() == JourneySpecDefinition.DocumentStatus.REQUIRED));
        assertTrue(unresolved.resolvedSignature().evaluatedDocuments().stream()
                .anyMatch(d -> "student_id".equals(d.documentKey()) && d.status() == JourneySpecDefinition.DocumentStatus.NEEDS_CLARIFICATION));

        // 2. Confirmed STANDARD => student_campus_code is NOT applicable, student_id doc is NOT_APPLICABLE
        ImpactEvaluationResult standard = jigEngine.evaluate(loaded.spec(), Map.of(
                "membership_tier", new JourneyImpactGateEngine.FactSnapshot(
                        "membership_tier", "Membership Tier", FactState.CONFIRMED, "STANDARD", List.of(), true)
        ));
        assertEquals(ImpactEvaluationResult.DecisionStatus.SAFE_TO_PROCEED, standard.decisionStatus());
        assertEquals("4_BOOKS", standard.resolvedSignature().mockApplicationFields().get("lending_quota"));
        assertTrue(standard.resolvedSignature().evaluatedDocuments().stream()
                .anyMatch(d -> "student_id".equals(d.documentKey()) && d.status() == JourneySpecDefinition.DocumentStatus.NOT_APPLICABLE));

        // 3. Citations survive end-to-end into ImpactEvaluationResult
        assertFalse(standard.citations().isEmpty());
        assertTrue(standard.citations().stream().anyMatch(c ->
                "SRC-LIB-01".equals(c.sourceId()) && "https://example.test/library/charter".equals(c.sourceUrl())));
    }

    @Test
    void rejectsMalformedJsonAndBrokenFactReferences() {
        assertThrows(ApiException.class, () -> packLoader.parseAndValidate("{not valid json"));

        String brokenFactRef = UNRELATED_LIBRARY_PACK_JSON.replace(
                "\"whenFactsMatch\": { \"membership_tier\": \"STUDENT\" }",
                "\"whenFactsMatch\": { \"non_existent_fact\": \"STUDENT\" }"
        );
        ApiException ex = assertThrows(ApiException.class, () -> packLoader.parseAndValidate(brokenFactRef));
        assertEquals("INVALID_SERVICE_PACK", ex.getCode());
        assertTrue(ex.getMessage().contains("non_existent_fact"));

        String brokenSourceRef = UNRELATED_LIBRARY_PACK_JSON.replace(
                "\"sourceId\": \"SRC-LIB-01\"",
                "\"sourceId\": \"MISSING-SRC\""
        ).replaceFirst("\"sourceId\": \"MISSING-SRC\"", "\"sourceId\": \"SRC-LIB-01\"");
        ApiException srcEx = assertThrows(ApiException.class, () -> packLoader.parseAndValidate(brokenSourceRef));
        assertEquals("INVALID_SERVICE_PACK", srcEx.getCode());
    }

    @Test
    void containsWorkflowOnUnknownOrConflictingRulesAndExpiredPacks() {
        String unknownRuleJson = UNRELATED_LIBRARY_PACK_JSON.replaceFirst("\"status\": \"ACTIVE\"", "\"status\": \"UNKNOWN\"");
        JourneySpecDefinition unknownSpec = packLoader.parseAndValidate(unknownRuleJson);

        ImpactEvaluationResult eval = jigEngine.evaluate(unknownSpec, Map.of(
                "membership_tier", new JourneyImpactGateEngine.FactSnapshot(
                        "membership_tier", "Membership Tier", FactState.CONFIRMED, "STANDARD", List.of(), true)
        ));
        assertEquals(ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED, eval.decisionStatus());
        assertTrue(eval.containedRuleKeys().contains("rule_student_tier"));
        assertTrue(eval.runnableNodeKeys().contains("welcome_intake"));
        assertTrue(eval.heldNodeKeys().contains("card_issuance"));

        // Expired pack date triggers STOPPED_AND_REFERRED
        JourneySpecDefinition activeSpec = packLoader.parseAndValidate(UNRELATED_LIBRARY_PACK_JSON);
        ImpactEvaluationResult expiredEval = jigEngine.evaluate(activeSpec, Map.of(), LocalDate.of(2028, 1, 15));
        assertEquals(ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED, expiredEval.decisionStatus());
        assertTrue(expiredEval.explanation().toLowerCase().contains("expired"));
    }

    @Test
    void supportsVersionComparisonAndSafeRollback() {
        ServicePackEntity v1 = packLoader.saveValidatedPack("city-library-card-test", 1, UNRELATED_LIBRARY_PACK_JSON, true, null);
        String v2Json = UNRELATED_LIBRARY_PACK_JSON.replace("\"1.0.0-test\"", "\"2.0.0-test\"");
        ServicePackEntity v2 = packLoader.saveValidatedPack("city-library-card-test", 2, v2Json, true, v1.getId());

        var diff = packLoader.compareVersions(v1.getId(), v2.getId());
        assertEquals(1, diff.fromVersion());
        assertEquals(2, diff.toVersion());

        ServicePackEntity rolledBack = packLoader.rollback(v2.getId());
        assertEquals(v1.getId(), rolledBack.getId());
        assertEquals("PUBLISHED", packRepo.findById(v1.getId()).orElseThrow().getPublicationStatus());
        assertEquals("ARCHIVED", packRepo.findById(v2.getId()).orElseThrow().getPublicationStatus());
    }

    @Test
    void productionConfigBlocksSyntheticPacks() {
        packLoader.saveValidatedPack("city-library-card-test", 1, UNRELATED_LIBRARY_PACK_JSON, true, null);

        NagrikProperties prodProps = new NagrikProperties(
                new NagrikProperties.Cors("http://localhost:3000"),
                new NagrikProperties.Admin("secret", false),
                new NagrikProperties.Sarvam("", "https://api.sarvam.ai", "saaras:v4", "bulbul:v3", "shubh"),
                new NagrikProperties.Gemini("", "https://generativelanguage.googleapis.com", "gemini-3.8-flash"),
                new NagrikProperties.Packs(false) // PROD: synthetic strictly disallowed!
        );
        ServicePackLoaderService prodLoader = new ServicePackLoaderService(packRepo, objectMapper, prodProps);

        ApiException ex = assertThrows(ApiException.class,
                () -> prodLoader.resolveActivePack("city-library-card-test", null, LocalDate.of(2026, 12, 21)));
        assertEquals("SERVICE_PACK_UNAVAILABLE", ex.getCode());
    }

    @Test
    void geminiGeneratesDynamicSchemaFromActivePackAndNeverConfirmsFacts() {
        JourneySpecDefinition librarySpec = packLoader.parseAndValidate(UNRELATED_LIBRARY_PACK_JSON);
        NagrikProperties props = new NagrikProperties(
                new NagrikProperties.Cors("http://localhost:3000"),
                new NagrikProperties.Admin("", true),
                new NagrikProperties.Sarvam("", "https://api.sarvam.ai", "saaras:v4", "bulbul:v3", "shubh"),
                new NagrikProperties.Gemini("fake-key-for-mock", "https://generativelanguage.googleapis.com", "gemini-3.8-flash"),
                new NagrikProperties.Packs(true)
        );
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiSemanticService gemini = new GeminiSemanticService(props, objectMapper, builder.build());

        // Hostile response tries to CONFIRMED membership_tier and sneak in old certificate key service_type
        String responseJson = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "[{\\"factKey\\":\\"membership_tier\\",\\"proposedValue\\":\\"STUDENT\\",\\"proposedState\\":\\"CONFIRMED\\",\\"reason\\":\\"try confirm\\"},{\\"factKey\\":\\"service_type\\",\\"proposedValue\\":\\"INCOME_CERTIFICATE\\",\\"proposedState\\":\\"CANDIDATE\\",\\"reason\\":\\"wrong pack key\\"}]"
                      }]
                    }
                  }]
                }
                """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.generationConfig.responseSchema.items.properties.factKey.enum[0]").value("membership_tier"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.items.properties.factKey.enum[1]").value("student_campus_code"))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        var result = gemini.extractCandidateFacts("I want a student library membership", librarySpec);

        server.verify();
        assertTrue(result.liveModelUsed());
        assertEquals(1, result.facts().size());
        assertEquals("membership_tier", result.facts().getFirst().factKey());
        assertEquals(FactState.CANDIDATE, result.facts().getFirst().proposedState()); // Never CONFIRMED!
    }
}
