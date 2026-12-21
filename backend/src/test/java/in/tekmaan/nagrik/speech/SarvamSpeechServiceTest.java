package in.tekmaan.nagrik.speech;

import in.tekmaan.nagrik.config.NagrikProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * Automated unit tests for SarvamSpeechService using MockRestServiceServer.
 * NOTE: These tests verify STT/TTS request structure, headers, validation, parsing,
 * and error handling deterministically via mocked HTTP. They do NOT prove live
 * connectivity to Sarvam AI (which requires a real SARVAM_API_KEY).
 */
class SarvamSpeechServiceTest {

    private static final String FAKE_KEY = "sarvam-secret-do-not-leak-98765";
    private final ObjectMapper objectMapper = new ObjectMapper();

    private NagrikProperties propertiesWithKey(String apiKey) {
        return new NagrikProperties(
                new NagrikProperties.Cors("http://localhost:3000"),
                new NagrikProperties.Admin("", true),
                new NagrikProperties.Sarvam(apiKey, "https://api.sarvam.ai", "saaras:v4", "bulbul:v3", "shubh"),
                new NagrikProperties.Gemini("", "https://generativelanguage.googleapis.com", "gemini-3.8-flash")
        );
    }

    @Test
    void sttFallsBackHonestlyWhenKeyMissing() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamSpeechService service = new SarvamSpeechService(propertiesWithKey(""), objectMapper, builder.build());

        var res = service.transcribe(new byte[]{1, 2, 3}, "turn.webm", "hi-IN", "transcribe");

        server.verify();
        assertFalse(res.liveProviderUsed());
        assertEquals("SARVAM_NOT_CONFIGURED", res.provider());
        assertEquals("", res.transcript());
        assertTrue(res.providerAlternatives().isEmpty());
        assertTrue(res.notice().contains("SARVAM_API_KEY is not configured"));
    }

    @Test
    void sttSendsMultipartRequestAndParsesTranscriptAndDetectedLanguage() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamSpeechService service = new SarvamSpeechService(propertiesWithKey(FAKE_KEY), objectMapper, builder.build());

        String sttResponse = """
                {
                  "transcript": "मुझे आय प्रमाण पत्र चाहिए",
                  "language_code": "hi-IN"
                }
                """;

        server.expect(requestTo("https://api.sarvam.ai/speech-to-text"))
                .andExpect(requestTo(not(containsString(FAKE_KEY))))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-subscription-key", FAKE_KEY))
                .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
                .andRespond(withSuccess(sttResponse, MediaType.APPLICATION_JSON));

        var res = service.transcribe(new byte[]{10, 20, 30, 40}, "citizen.webm", "hi-IN", "transcribe");

        server.verify();
        assertTrue(res.liveProviderUsed());
        assertEquals("SARVAM_AI", res.provider());
        assertEquals("saaras:v4", res.model());
        assertEquals("मुझे आय प्रमाण पत्र चाहिए", res.transcript());
        assertEquals("hi-IN", res.languageCode());
        assertTrue(res.providerAlternatives().isEmpty()); // Never fabricates N-best
        assertNull(res.notice());
    }

    @Test
    void sttRejectsEmptyOversizedAndUnsupportedAudioWithoutCallingApi() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamSpeechService service = new SarvamSpeechService(propertiesWithKey(FAKE_KEY), objectMapper, builder.build());

        var emptyRes = service.transcribe(new byte[0], "turn.wav", "en-IN", "transcribe");
        assertFalse(emptyRes.liveProviderUsed());
        assertEquals("INVALID_AUDIO", emptyRes.provider());

        var bigRes = service.transcribe(new byte[SarvamSpeechService.MAX_AUDIO_BYTES + 1], "turn.wav", "en-IN", "transcribe");
        assertFalse(bigRes.liveProviderUsed());
        assertEquals("AUDIO_TOO_LARGE", bigRes.provider());

        var badFmtRes = service.transcribe(new byte[]{1, 2, 3}, "malware.exe", "te-IN", "transcribe");
        assertFalse(badFmtRes.liveProviderUsed());
        assertEquals("UNSUPPORTED_AUDIO_FORMAT", badFmtRes.provider());

        server.verify(); // Zero external HTTP calls
    }

    @Test
    void sttHandlesErrorsWithoutLeakingApiKey() {
        for (HttpStatus status : new HttpStatus[]{HttpStatus.UNAUTHORIZED, HttpStatus.TOO_MANY_REQUESTS, HttpStatus.UNPROCESSABLE_ENTITY, HttpStatus.BAD_GATEWAY}) {
            RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            SarvamSpeechService service = new SarvamSpeechService(propertiesWithKey(FAKE_KEY), objectMapper, builder.build());

            server.expect(requestTo("https://api.sarvam.ai/speech-to-text"))
                    .andRespond(withStatus(status).body("failure " + FAKE_KEY));

            var res = service.transcribe(new byte[]{1, 2, 3}, "turn.wav", "te-IN", "transcribe");

            server.verify();
            assertFalse(res.liveProviderUsed());
            assertEquals("SARVAM_ERROR", res.provider());
            assertEquals("", res.transcript());
            assertFalse(res.notice().contains(FAKE_KEY), "API key must never leak in STT notice");
        }
    }

    @Test
    void ttsSendsJsonRequestAndReturnsPlayableAudioBase64() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamSpeechService service = new SarvamSpeechService(propertiesWithKey(FAKE_KEY), objectMapper, builder.build());

        String ttsResponse = """
                {
                  "audios": ["UklGRiQAAABXQVZFZm10IBAAAAABAAEA"]
                }
                """;

        server.expect(requestTo("https://api.sarvam.ai/text-to-speech"))
                .andExpect(requestTo(not(containsString(FAKE_KEY))))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-subscription-key", FAKE_KEY))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.language_code").value("te-IN"))
                .andExpect(jsonPath("$.model").value("bulbul:v3"))
                .andExpect(jsonPath("$.speaker").value("shubh"))
                .andExpect(jsonPath("$.output_audio_codec").value("wav"))
                .andRespond(withSuccess(ttsResponse, MediaType.APPLICATION_JSON));

        var res = service.synthesize("నమస్కారం! నాగరిక్ కు స్వాగతం.", "te-IN");

        server.verify();
        assertTrue(res.liveProviderUsed());
        assertEquals("SARVAM_AI", res.provider());
        assertEquals("bulbul:v3", res.model());
        assertEquals("audio/wav", res.mimeType());
        assertNotNull(res.audioBase64());
        assertNull(res.notice());
    }

    @Test
    void ttsValidatesTextLanguageAndHandlesErrorsWithoutLeakingKey() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sarvam.ai");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SarvamSpeechService service = new SarvamSpeechService(propertiesWithKey(FAKE_KEY), objectMapper, builder.build());

        var blankRes = service.synthesize("   ", "en-IN");
        assertFalse(blankRes.liveProviderUsed());
        assertEquals("INVALID_TEXT", blankRes.provider());

        var badLangRes = service.synthesize("Hello", "fr-FR");
        assertFalse(badLangRes.liveProviderUsed());
        assertEquals("UNSUPPORTED_LANGUAGE", badLangRes.provider());

        server.expect(requestTo("https://api.sarvam.ai/text-to-speech"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("rate limit " + FAKE_KEY));

        var errRes = service.synthesize("Hello citizen", "en-IN");
        server.verify();
        assertFalse(errRes.liveProviderUsed());
        assertEquals("SARVAM_ERROR", errRes.provider());
        assertNull(errRes.audioBase64());
        assertFalse(errRes.notice().contains(FAKE_KEY), "API key must never leak in TTS notice");
    }
}
