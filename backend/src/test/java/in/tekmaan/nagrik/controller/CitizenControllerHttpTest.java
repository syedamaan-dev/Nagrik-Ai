package in.tekmaan.nagrik.controller;

import in.tekmaan.nagrik.facts.ConversationFactCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end HTTP layer tests covering all citizen and admin REST endpoints,
 * request validation, immutable fact confirmation/correction, clarification answers,
 * case lookup, voice unconfigured fallback, and admin security protection.
 */
@SpringBootTest
@ActiveProfiles("test")
class CitizenControllerHttpTest {

    @Autowired
    private WebApplicationContext context;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc() {
        return MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void healthEndpointReportsUpAndIntegrationFlags() throws Exception {
        mockMvc().perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("nagrik-backend"))
                .andExpect(jsonPath("$.integrations.sarvamConfigured").isBoolean())
                .andExpect(jsonPath("$.integrations.sarvamStatus").isString())
                .andExpect(jsonPath("$.integrations.geminiConfigured").isBoolean())
                .andExpect(jsonPath("$.integrations.geminiStatus").isString())
                .andExpect(jsonPath("$.integrations.postgresqlConnected").value(true))
                .andExpect(jsonPath("$.persistence").value("SPRING_JDBC_CLIENT"));
    }

    @Test
    void fullCitizenJourneyHttpFlowWorksEndToEnd() throws Exception {
        MockMvc mvc = mockMvc();

        // 1. Create session explicitly bound to the synthetic demo pack
        MvcResult createRes = mvc.perform(post("/api/v1/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preferredLanguage\":\"en-IN\",\"channel\":\"WEB_VOICE\",\"citizenDisplayName\":\"Demo Citizen\",\"packKey\":\"income-residence-certificate-demo\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andReturn();
        String sessionId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("id").asString();

        // 2. Get full session snapshot (no NPE on empty/initial state)
        MvcResult snapRes = mvc.perform(get("/api/v1/sessions/" + sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.session.id").value(sessionId))
                .andExpect(jsonPath("$.facts", hasSize(5)))
                .andExpect(jsonPath("$.workflowNodes", hasSize(5)))
                .andExpect(jsonPath("$.openClarifications", not(empty())))
                .andReturn();

        JsonNode snap = objectMapper.readTree(snapRes.getResponse().getContentAsString());
        String serviceTypeFactId = findFactId(snap, "service_type");
        String caseId = snap.path("caseFile").path("id").asString();
        String caseRef = snap.path("caseFile").path("caseReference").asString();
        String initialEvaluationId = snap.path("latestImpact").path("id").asString();
        mvc.perform(get("/api/v1/sessions/" + sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latestImpact.id").value(initialEvaluationId));

        // 3. Submit text turn via canonical /api/v1/text/turn
        mvc.perform(post("/api/v1/text/turn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"" + sessionId + "\",\"text\":\"I need a fresh urban income certificate\",\"languageCode\":\"en-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.safetyRefusal").value(false))
                .andExpect(jsonPath("$.impactEvaluation.materialDivergenceDetected").value(true));

        // 4. Confirm fact by ID and then correct it (immutable history)
        mvc.perform(post("/api/v1/facts/" + serviceTypeFactId + "/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"INCOME_CERTIFICATE\",\"reason\":\"Citizen confirmed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CONFIRMED"))
                .andExpect(jsonPath("$.factValue").value("INCOME_CERTIFICATE"));

        mvc.perform(post("/api/v1/facts/" + serviceTypeFactId + "/correct")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"RESIDENCE_CERTIFICATE\",\"reason\":\"Citizen corrected\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.factValue").value("RESIDENCE_CERTIFICATE"));

        // 5. Validation error on invalid enum value
        mvc.perform(post("/api/v1/facts/" + serviceTypeFactId + "/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"PASSPORT\",\"reason\":\"Invalid value\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FACT_VALUE"));

        // 6. Answer a clarification that is still open after the preceding fact updates
        MvcResult currentSnapRes = mvc.perform(get("/api/v1/sessions/" + sessionId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode openClarification = objectMapper.readTree(currentSnapRes.getResponse().getContentAsString())
                .path("openClarifications").get(0);
        String clarificationId = openClarification.path("id").asString();
        String clarificationFactKey = openClarification.path("factKey").asString();
        String clarificationAnswer = objectMapper.readTree(openClarification.path("optionsJson").asString())
                .get(0).asString();
        mvc.perform(post("/api/v1/clarifications/" + clarificationId + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answerValue\":\"" + clarificationAnswer + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedFact.factKey").value(clarificationFactKey))
                .andExpect(jsonPath("$.updatedFact.state").value("CONFIRMED"));

        // 7. Stateless journey evaluation
        mvc.perform(post("/api/v1/journeys/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "journeyKey": "income-residence-certificate-demo",
                                  "facts": {
                                    "service_type": { "value": "RESIDENCE_CERTIFICATE", "state": "CONFIRMED", "candidateValues": [] },
                                    "application_mode": { "value": "FRESH", "state": "CONFIRMED", "candidateValues": [] },
                                    "locality_type": { "value": "URBAN", "state": "CONFIRMED", "candidateValues": [] }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decisionStatus").value("SAFE_TO_PROCEED"))
                .andExpect(jsonPath("$.heldNodeKeys", empty()));

        // 8. Case lookup by UUID and by caseReference
        mvc.perform(get("/api/v1/cases/" + caseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseReference").value(caseRef));
        mvc.perform(get("/api/v1/cases/" + caseRef))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId));

        // 9. Messages history
        mvc.perform(get("/api/v1/sessions/" + sessionId + "/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));

        // 10. Voice turn without SARVAM_API_KEY returns honest unconfigured response (never fabricated)
        MockMultipartFile audio = new MockMultipartFile("file", "turn.webm", "audio/webm", new byte[]{1, 2, 3, 4});
        mvc.perform(multipart("/api/v1/voice/turn")
                        .file(audio)
                        .param("sessionId", sessionId)
                        .param("languageCode", "en-IN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveProviderUsed").value(false))
                .andExpect(jsonPath("$.provider").value("SARVAM_NOT_CONFIGURED"));

        // 11. Request validation rejects blank text turn
        mvc.perform(post("/api/v1/text/turn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"" + sessionId + "\",\"text\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Verify immutable fact_events preserved both confirm & correct
        MvcResult afterRes = mvc.perform(get("/api/v1/sessions/" + sessionId)).andReturn();
        JsonNode after = objectMapper.readTree(afterRes.getResponse().getContentAsString());
        assertTrue(after.path("factEvents").size() >= 2);
    }

    @Test
    void reportedIncomeIsClarifiedAsContextAndDoesNotChangeOfficialJigRules() throws Exception {
        MockMvc mvc = mockMvc();
        MvcResult createRes = mvc.perform(post("/api/v1/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preferredLanguage\":\"en-IN\",\"channel\":\"WEB_TEXT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String sessionId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("id").asString();

        mvc.perform(post("/api/v1/text/turn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"" + sessionId
                                + "\",\"text\":\"My income is 15000\",\"languageCode\":\"en-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.impactEvaluation.decisionStatus").value("STOPPED_AND_REFERRED"));

        MvcResult snapshotRes = mvc.perform(get("/api/v1/sessions/" + sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openClarifications", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();
        JsonNode snapshot = objectMapper.readTree(snapshotRes.getResponse().getContentAsString());
        JsonNode amountFact = null;
        JsonNode periodClarification = null;
        for (JsonNode fact : snapshot.path("facts")) {
            if (ConversationFactCatalog.REPORTED_INCOME_AMOUNT.equals(fact.path("factKey").asString())) {
                amountFact = fact;
            }

        }
        for (JsonNode clarification : snapshot.path("openClarifications")) {
            if (ConversationFactCatalog.REPORTED_INCOME_PERIOD.equals(clarification.path("factKey").asString())) {
                periodClarification = clarification;
            }
        }
        assertNotNull(amountFact);
        assertEquals("15000", amountFact.path("factValue").asString());
        assertEquals("CANDIDATE", amountFact.path("state").asString());
        assertNotNull(periodClarification);
        assertTrue(periodClarification.path("impactSummary").asString().contains("not an official eligibility rule"));

        mvc.perform(post("/api/v1/clarifications/" + periodClarification.path("id").asString() + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answerValue\":\"MONTHLY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedFact.factKey").value(ConversationFactCatalog.REPORTED_INCOME_PERIOD))
                .andExpect(jsonPath("$.updatedFact.factValue").value("MONTHLY"))
                .andExpect(jsonPath("$.updatedFact.state").value("CONFIRMED"))
                .andExpect(jsonPath("$.impactEvaluation.decisionStatus").value("STOPPED_AND_REFERRED"));

        mvc.perform(get("/api/v1/sessions/" + sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facts[?(@.factKey == 'reported_income_amount')].state").value(hasItem("CONFIRMED")))
                .andExpect(jsonPath("$.latestImpactEvaluation.decisionStatus").value("STOPPED_AND_REFERRED"));
    }

    @Test
    void ePassNavigationReturnsUsefulCitizenReplyWhileJigRemainsReferred() throws Exception {
        MockMvc mvc = mockMvc();
        MvcResult createRes = mvc.perform(post("/api/v1/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preferredLanguage\":\"en-IN\",\"channel\":\"WEB_TEXT\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String sessionId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("id").asString();

        MvcResult turnRes = mvc.perform(post("/api/v1/text/turn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"" + sessionId
                                + "\",\"text\":\"I have to apply ePASS\",\"languageCode\":\"en-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.impactEvaluation.decisionStatus").value("STOPPED_AND_REFERRED"))
                .andExpect(jsonPath("$.impactEvaluation.citizenClarification.factKey").exists())
                .andExpect(jsonPath("$.impactEvaluation.citizenExplanation",
                        containsString("cannot confirm scholarship eligibility")))
                .andReturn();

        JsonNode turn = objectMapper.readTree(turnRes.getResponse().getContentAsString());
        String assistant = turn.path("assistantMessage").path("content").asString();
        assertTrue(assistant.contains("Of course!"));
        assertTrue(assistant.contains("Telangana ePASS"));
        assertTrue(assistant.contains("Let's start with the most important missing detail."));
        assertFalse(assistant.contains("rule_eligibility_thresholds_unverified_202627"));

        MvcResult snapshotRes = mvc.perform(get("/api/v1/sessions/" + sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openClarifications", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();
        JsonNode snapshot = objectMapper.readTree(snapshotRes.getResponse().getContentAsString());
        JsonNode clarification = snapshot.path("openClarifications").get(0);
        assertTrue(clarification.path("questionText").asString().length() > 10);
        JsonNode options = objectMapper.readTree(clarification.path("optionsJson").asString());
        assertTrue(options.size() > 0);

        mvc.perform(post("/api/v1/clarifications/" + clarification.path("id").asString() + "/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answerValue\":\"" + options.get(0).asString() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedFact.state").value("CONFIRMED"))
                .andExpect(jsonPath("$.impactEvaluation.decisionStatus").value("STOPPED_AND_REFERRED"))
                .andExpect(jsonPath("$.assistantMessage.content",
                        not(containsString("rule_eligibility_thresholds_unverified_202627"))));
    }

    @Test
    void adminEndpointsRejectUnauthenticatedAndAllowDevAdminInDevProfile() throws Exception {
        MockMvc mvc = mockMvc();

        mvc.perform(get("/api/v1/admin/service-packs"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/admin/service-packs")
                        .header("X-Dev-Role", "dev-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        mvc.perform(get("/api/v1/admin/audit-events")
                        .header("X-Dev-Role", "dev-admin"))
                .andExpect(status().isOk());
    }

    private String findFactId(JsonNode snapshot, String factKey) {
        for (JsonNode fact : snapshot.path("facts")) {
            if (factKey.equals(fact.path("factKey").asString())) {
                return fact.path("id").asString();
            }
        }
        throw new AssertionError("Fact not found in snapshot: " + factKey);
    }
}
