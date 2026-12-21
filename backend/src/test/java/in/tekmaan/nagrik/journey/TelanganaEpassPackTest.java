package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.config.DatabaseMigrationRunner;
import in.tekmaan.nagrik.conversation.ConversationService;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.gemini.GeminiSemanticService;
import in.tekmaan.nagrik.knowledge.KnowledgeService;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.entity.SessionEntity;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies Task 08:
 * - Version-tracked DatabaseMigrationRunner skips already-applied V1/V2 on restart.
 * - Source-grounded Telangana ePASS 2026-27 pack loads, validates, and runs through JIG.
 * - All synthetic ePASS scenarios verify document statuses, EBC exemption, CET conditional,
 *   Intermediate BIE dep, study-gap MRO rule, SC conflict rule, and UNKNOWN containment.
 * - Gemini fails safely with NO_ACTIVE_SERVICE_PACK when no active spec is provided.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TelanganaEpassPackTest {

    @Autowired
    private DatabaseMigrationRunner migrationRunner;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private ServicePackLoaderService packLoader;

    @Autowired
    private ServicePackRepository packRepo;

    @Autowired
    private JourneyImpactGateEngine jigEngine;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private GeminiSemanticService geminiService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void migrationRunnerIsIdempotentAcrossRestarts() {
        Integer beforeCount = jdbcClient.sql("SELECT COUNT(*) FROM schema_migrations")
                .query(Integer.class).single();
        assertEquals(3, beforeCount); // V1, V2, and V3 recorded

        // Simulate second backend restart against the same database
        assertDoesNotThrow(() -> migrationRunner.runMigrations());

        Integer afterCount = jdbcClient.sql("SELECT COUNT(*) FROM schema_migrations")
                .query(Integer.class).single();
        assertEquals(3, afterCount);
    }

    @Test
    void epassPackIsSeededPublishedAndSessionBound() {
        ServicePackEntity entity = packRepo.findByPackKeyAndVersion(KnowledgeService.EPASS_PACK_KEY, 1)
                .orElseThrow(() -> new AssertionError("ePASS pack must be seeded"));
        assertFalse(entity.isSynthetic());
        assertEquals("STATE_TELANGANA", entity.getJurisdiction());
        assertEquals("2026-27", entity.getAcademicYear());
        assertEquals("FRESH", entity.getJourneyType());
        assertEquals("PUBLISHED", entity.getPublicationStatus());
        assertEquals(LocalDate.of(2027, 3, 31), entity.getEffectiveTo());
        assertNotNull(entity.getChecksum());

        // Creating a default session binds to telangana-epass-pms-fresh-2026-27 v1
        SessionEntity session = conversationService.createSession("en-IN", "WEB_TEXT", "Synthetic Student");
        assertEquals(KnowledgeService.EPASS_PACK_KEY, session.getJourneyKey());
        assertEquals(entity.getId(), session.getServicePackId());
        assertEquals(1, session.getServicePackVersion());
    }

    @Test
    void executesAllSyntheticEpassScenariosWithCitationsAndContainment() throws Exception {
        var loaded = packLoader.resolveActivePack(KnowledgeService.EPASS_PACK_KEY, 1, LocalDate.of(2026, 12, 21));
        JourneySpecDefinition spec = loaded.spec();

        ClassPathResource scenarioRes = new ClassPathResource(
                "datasets/telangana/epass/pms-fresh-2026-27/synthetic-test-scenarios.json");
        JsonNode root = objectMapper.readTree(scenarioRes.getContentAsString(StandardCharsets.UTF_8));

        for (JsonNode sc : root.path("scenarios")) {
            String scId = sc.path("id").asString();
            Map<String, JourneyImpactGateEngine.FactSnapshot> facts = new LinkedHashMap<>();

            for (var entry : sc.path("facts").properties()) {
                String fk = entry.getKey();
                String val = entry.getValue().asString();
                JourneySpecDefinition.FactDefinition def = spec.facts().stream()
                        .filter(f -> f.factKey().equals(fk))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("Unknown factKey " + fk + " in " + scId));
                facts.put(fk, new JourneyImpactGateEngine.FactSnapshot(
                        fk, def.label(), FactState.CONFIRMED, val, List.of(), def.critical()));
            }

            ImpactEvaluationResult eval = jigEngine.evaluate(spec, facts, LocalDate.of(2026, 12, 21));

            // Always contains unverified 404 eligibility/rejection rules
            assertEquals(ImpactEvaluationResult.DecisionStatus.STOPPED_AND_REFERRED, eval.decisionStatus(), scId);
            assertTrue(eval.runnableNodeKeys().contains("intake_and_ssc"), scId);
            assertTrue(eval.runnableNodeKeys().contains("official_portal_handoff"), scId);

            // Check expected contained rule keys
            for (JsonNode r : sc.path("expectContainedRuleKeys")) {
                assertTrue(eval.containedRuleKeys().contains(r.asString()),
                        "Expected contained rule " + r.asString() + " in " + scId);
            }

            // Check expected mock fields
            for (var mf : sc.path("expectMockField").properties()) {
                assertEquals(mf.getValue().asString(),
                        eval.resolvedSignature().mockApplicationFields().get(mf.getKey()),
                        "Mock field mismatch in " + scId);
            }

            // Check expected document statuses
            for (var ds : sc.path("expectDocStatus").properties()) {
                String docKey = ds.getKey();
                String expectedStatus = ds.getValue().asString();
                var evaluated = eval.resolvedSignature().evaluatedDocuments().stream()
                        .filter(d -> d.documentKey().equals(docKey))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("Missing doc " + docKey + " in " + scId));
                assertEquals(expectedStatus, evaluated.status().name(), "Doc status mismatch for " + docKey + " in " + scId);
            }

            // Citations must reference official telanganaepass.cgg.gov.in URL
            assertTrue(eval.citations().stream().anyMatch(c ->
                    c.sourceUrl() != null && c.sourceUrl().startsWith("https://telanganaepass.cgg.gov.in/")),
                    "Missing official ePASS source URL citation in " + scId);
        }
    }

    @Test
    void geminiFailsSafelyWithoutActiveServicePack() {
        var res = geminiService.extractCandidateFacts("I need an income certificate", null);
        assertFalse(res.liveModelUsed());
        assertEquals("NO_ACTIVE_SERVICE_PACK", res.provider());
        assertTrue(res.facts().isEmpty());
    }
}
