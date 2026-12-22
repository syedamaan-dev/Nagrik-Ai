package in.tekmaan.nagrik.translation;

import in.tekmaan.nagrik.config.NagrikProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class SarvamTranslationServiceTest {

    private static final String TEST_KEY = "test-sarvam-key";
    private final ObjectMapper objectMapper = new ObjectMapper();

    private NagrikProperties properties() {
        return new NagrikProperties(
                new NagrikProperties.Cors("https://nagrik-brown.vercel.app"),
                new NagrikProperties.Admin("", false),
                new NagrikProperties.Sarvam(TEST_KEY, "https://api.sarvam.ai", null, null, null),
                new NagrikProperties.Gemini("", null, null)
        );
    }

    @Test
    void translatesWithMayuraAndRedactsSensitiveIdentifiersWhilePreservingTokens() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamTranslationService service =
                new SarvamTranslationService(properties(), objectMapper, builder.build());

        server.expect(requestTo("https://api.sarvam.ai/translate"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(header("api-subscription-key", TEST_KEY))
                .andExpect(jsonPath("$.source_language_code").value("en-IN"))
                .andExpect(jsonPath("$.target_language_code").value("te-IN"))
                .andExpect(jsonPath("$.model").value("mayura:v1"))
                .andExpect(jsonPath("$.input").value(
                        "Please keep NAGRIK_KEEP_0_TOKEN available for NAGRIK_KEEP_1_TOKEN. NAGRIK_KEEP_2_TOKEN."))
                .andRespond(withSuccess("""
                        {"translated_text":"దయచేసి NAGRIK_KEEP_0_TOKEN అందుబాటులో ఉంచండి: NAGRIK_KEEP_1_TOKEN. NAGRIK_KEEP_2_TOKEN."}
                        """, MediaType.APPLICATION_JSON));

        SarvamTranslationService.TranslationResult result = service.translateAssistantText(
                "Please keep ₹15,000 available for ePASS. Aadhaar 1234 5678 9012.",
                "te-IN",
                "modern-colloquial");

        server.verify();
        assertEquals("TRANSLATED", result.status());
        assertEquals("Please keep ₹15,000 available for ePASS. Aadhaar 1234 5678 9012.", result.originalText());
        assertTrue(result.text().contains("₹15,000"));
        assertTrue(result.text().contains("ePASS"));
        assertTrue(result.text().contains("[REDACTED ID]"));
        assertFalse(result.text().contains("1234 5678 9012"));
        assertEquals("AVAILABLE", service.getLastStatus());
    }

    @Test
    void returnsOriginalTextAndVisibleStatusWhenProviderIsRateLimited() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamTranslationService service =
                new SarvamTranslationService(properties(), objectMapper, builder.build());

        server.expect(requestTo("https://api.sarvam.ai/translate"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("quota exceeded"));

        String source = "Your application is ready for review.";
        SarvamTranslationService.TranslationResult result =
                service.translateAssistantText(source, "hi-IN", "formal");

        server.verify();
        assertEquals(source, result.text());
        assertNull(result.originalText());
        assertEquals("QUOTA_EXCEEDED", result.status());
        assertNotNull(result.notice());
        assertEquals("QUOTA_EXCEEDED", service.getLastStatus());
    }

    @Test
    void doesNotCallProviderForEnglishOrWhenSarvamIsUnconfigured() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamTranslationService service =
                new SarvamTranslationService(properties(), objectMapper, builder.build());

        var english = service.translateAssistantText("Hello", "en-IN", "formal");
        assertEquals("ORIGINAL", english.status());

        NagrikProperties disabledProperties = new NagrikProperties(
                new NagrikProperties.Cors(""),
                new NagrikProperties.Admin("", false),
                new NagrikProperties.Sarvam("", "https://api.sarvam.ai", null, null, null),
                new NagrikProperties.Gemini("", null, null));
        SarvamTranslationService disabled =
                new SarvamTranslationService(disabledProperties, objectMapper, builder.build());
        var fallback = disabled.translateAssistantText("नमस्ते", "hi-IN", "formal");

        server.verify();
        assertEquals("नमस्ते", fallback.text());
        assertEquals("NOT_CONFIGURED", fallback.status());
        assertNotNull(fallback.notice());
    }
}
