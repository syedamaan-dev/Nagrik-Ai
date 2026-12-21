package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.facts.FactState;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validates the versioned DEVELOPMENT ONLY demo dataset JSON and executes every
 * counterfactual, positive, conflicting, unsupported, and negative validation scenario
 * through the deterministic Journey-Impact Gate (JIG) engine.
 */
class DemoDatasetValidatorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SyntheticJourneyCatalog catalog = new SyntheticJourneyCatalog();
    private final CriticalFactMapper factMapper = new CriticalFactMapper();
    private final JourneyImpactGateEngine jigEngine = new JourneyImpactGateEngine();

    private JsonNode loadDataset() throws Exception {
        ClassPathResource resource = new ClassPathResource("datasets/development-demo-dataset.v1.json");
        assertTrue(resource.exists(), "development-demo-dataset.v1.json must exist on classpath");
        try (InputStream is = resource.getInputStream()) {
            return objectMapper.readTree(is);
        }
    }

    @Test
    void datasetIsExplicitlyLabelledDevelopmentOnlyAndMatchesSpec() throws Exception {
        JsonNode root = loadDataset();
        assertTrue(root.path("syntheticFixture").asBoolean(false));
        assertEquals("DEVELOPMENT ONLY", root.path("label").asString());
        assertTrue(root.path("disclaimer").asString().contains("DEVELOPMENT ONLY"));
        assertTrue(root.path("services").size() >= 1);
        assertEquals(5, root.path("facts").size());
        assertTrue(root.path("documents").size() >= 4);
        assertEquals(5, root.path("workflowNodes").size());
        assertTrue(root.path("counterfactualTestCases").size() >= 5);
    }

    @Test
    void allCounterfactualAndBoundaryScenariosMatchExpectedSignatures() throws Exception {
        JsonNode root = loadDataset();
        JourneySpecDefinition spec = catalog.getDemoSpec();

        for (JsonNode tc : root.path("counterfactualTestCases")) {
            String tcId = tc.path("id").asString();
            Map<String, JourneyImpactGateEngine.FactSnapshot> snapshots = new LinkedHashMap<>();

            for (var entry : tc.path("facts").properties()) {
                String factKey = entry.getKey();
                JsonNode fNode = entry.getValue();
                FactState state = FactState.valueOf(fNode.path("state").asString());
                String value = fNode.path("value").isNull() ? null : fNode.path("value").asString();
                List<String> candidates = new ArrayList<>();
                for (JsonNode c : fNode.path("candidateValues")) {
                    candidates.add(c.asString());
                }
                JourneySpecDefinition.FactDefinition def = factMapper.findFactDefinition(spec, factKey)
                        .orElseThrow(() -> new AssertionError("Unknown factKey in " + tcId + ": " + factKey));
                snapshots.put(factKey, new JourneyImpactGateEngine.FactSnapshot(
                        factKey, def.label(), state, value, candidates, def.critical()
                ));
            }

            ImpactEvaluationResult result = jigEngine.evaluate(spec, snapshots);

            assertEquals(
                    ImpactEvaluationResult.DecisionStatus.valueOf(tc.path("expectedDecisionStatus").asString()),
                    result.decisionStatus(),
                    "Decision status mismatch in " + tcId
            );
            assertEquals(
                    tc.path("expectedDivergence").asBoolean(),
                    result.materialDivergenceDetected(),
                    "Divergence flag mismatch in " + tcId
            );
            assertEquals(
                    tc.path("expectedPathway").asString(),
                    result.resolvedSignature().pathway(),
                    "Pathway mismatch in " + tcId
            );
            assertEquals(
                    tc.path("expectedNextAction").asString(),
                    result.resolvedSignature().nextPermittedAction(),
                    "Next permitted action mismatch in " + tcId
            );

            List<String> expectedHeld = toStringList(tc.path("expectedHeldNodes"));
            assertEquals(expectedHeld, result.heldNodeKeys(), "Held nodes mismatch in " + tcId);

            List<String> expectedRunnable = toStringList(tc.path("expectedRunnableNodes"));
            assertEquals(expectedRunnable, result.runnableNodeKeys(), "Runnable nodes mismatch in " + tcId);

            JsonNode expectedClarification = tc.path("expectedClarificationFact");
            if (expectedClarification.isNull()) {
                assertNull(result.minimumClarification(), "Expected no clarification in " + tcId);
            } else {
                assertNotNull(result.minimumClarification(), "Expected clarification in " + tcId);
                assertEquals(expectedClarification.asString(), result.minimumClarification().factKey(),
                        "Clarification fact mismatch in " + tcId);
            }
        }
    }

    @Test
    void negativeValidationCasesAreRejectedByCriticalFactMapper() throws Exception {
        JsonNode root = loadDataset();
        JourneySpecDefinition spec = catalog.getDemoSpec();

        for (JsonNode nv : root.path("negativeValidationCases")) {
            String factKey = nv.path("factKey").asString();
            String invalidVal = nv.path("invalidValue").asString();
            JourneySpecDefinition.FactDefinition def = factMapper.findFactDefinition(spec, factKey).orElseThrow();
            CriticalFactMapper.ValidationResult vr = factMapper.validateFactValue(def, invalidVal);
            assertFalse(vr.valid(), "Expected invalid value '" + invalidVal + "' to be rejected for " + factKey);
        }
    }

    private List<String> toStringList(JsonNode arrayNode) {
        List<String> out = new ArrayList<>();
        for (JsonNode n : arrayNode) {
            out.add(n.asString());
        }
        return out;
    }
}
