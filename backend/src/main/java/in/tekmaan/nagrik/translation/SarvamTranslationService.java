package in.tekmaan.nagrik.translation;

import in.tekmaan.nagrik.config.NagrikProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SarvamTranslationService {

    private static final Logger log = LoggerFactory.getLogger(SarvamTranslationService.class);
    private static final String DEFAULT_BASE_URL = "https://api.sarvam.ai";
    private static final String MODEL = "mayura:v1";
    private static final int MAX_INPUT_LENGTH = 1000;
    private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(600);
    private static final Duration READ_TIMEOUT = Duration.ofMillis(1400);
    private static final Pattern PRIVATE_IDENTIFIER = Pattern.compile(
            "(?iu)(?:(?:aadhaar|aadhar)(?:\\s+(?:no\\.?|number))?\\s*[:#-]?\\s*)?\\b\\d{4}[ -]?\\d{4}[ -]?\\d{4}\\b"
                    + "|\\b(?:bank\\s+)?(?:account|a/c)(?:\\s*(?:number|no\\.?))?\\s*[:#-]?\\s*\\d(?:[ -]?\\d){8,17}\\b"
    );
    private static final Pattern PROTECTED_TEXT = Pattern.compile(
            "(?iu)₹\\s?\\d[\\d,]*(?:\\.\\d+)?"
                    + "|\\b(?:INR|Rs\\.?)\\s?\\d[\\d,]*(?:\\.\\d+)?"
                    + "|\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b"
                    + "|\\b\\d{4}-\\d{2}-\\d{2}\\b"
                    + "|https?://\\S+"
                    + "|(?-i:\\b[A-Z]{2,}(?:_[A-Z0-9]+)*\\b)"
                    + "|\\b(?:SC|ST|BC|EBC|CET|BIE|MRO|UIDAI|ePASS|MeeSeva|Aadhaar)\\b"
                    + "|\\b(?:mandatory|conditional|not required|unverified|not verified|only if|exception)\\b"
                    + "|\\[REDACTED (?:ID|BANK ACCOUNT)]"
    );
    private static final Pattern PLACEHOLDER = Pattern.compile("NAGRIK_KEEP_(\\d+)_TOKEN");

    private final NagrikProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final AtomicReference<String> lastStatus = new AtomicReference<>("NOT_PROBED");
    private final AtomicReference<String> lastMessage = new AtomicReference<>();
    private final AtomicReference<String> lastCheckedAt = new AtomicReference<>();

    public record TranslationResult(String text, String originalText, String status, String notice) {}

    @Autowired
    public SarvamTranslationService(NagrikProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, buildDefaultRestClient(resolveBaseUrl(properties)));
    }

    public SarvamTranslationService(
            NagrikProperties properties,
            ObjectMapper objectMapper,
            RestClient restClient
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    public String getLastStatus() {
        return properties == null || properties.sarvam() == null || !properties.sarvam().isConfigured()
                ? "NOT_CONFIGURED"
                : lastStatus.get();
    }

    public String getLastMessage() {
        return lastMessage.get();
    }

    public String getLastCheckedAt() {
        return lastCheckedAt.get();
    }

    public TranslationResult translateAssistantText(String text, String targetLanguage, String mode) {
        if (text == null || text.isBlank()) {
            return original(text, "EMPTY_INPUT", null);
        }
        if ("en-IN".equalsIgnoreCase(targetLanguage)) {
            return original(text, "ORIGINAL", null);
        }
        if (!List.of("hi-IN", "te-IN").contains(targetLanguage)) {
            return original(text, "UNSUPPORTED_LANGUAGE", "Translation is unavailable for the selected language.");
        }
        NagrikProperties.Sarvam config = properties != null ? properties.sarvam() : null;
        if (config == null || !config.isConfigured()) {
            recordOutcome("NOT_CONFIGURED", "Sarvam translation is not configured.");
            return original(text, "NOT_CONFIGURED", "Showing the original English response.");
        }
        if (text.length() > MAX_INPUT_LENGTH) {
            recordOutcome("INPUT_TOO_LONG", "Translation input exceeded the provider limit.");
            return original(text, "INPUT_TOO_LONG", "Showing the original response because it is too long to translate.");
        }

        ProtectedInput protectedInput = protect(text);
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("input", protectedInput.text());
            body.put("source_language_code", "en-IN");
            body.put("target_language_code", targetLanguage);
            body.put("model", MODEL);
            body.put("mode", normalizeMode(mode));
            String raw = restClient.post()
                    .uri("/translate")
                    .header("api-subscription-key", config.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode response = objectMapper.readTree(raw);
            String translated = response.path("translated_text").asString("").trim();
            String restored = restore(translated, protectedInput.tokens());
            if (restored == null || restored.isBlank()) {
                recordOutcome("INVALID_RESPONSE", "Sarvam returned an empty or altered translation.");
                return original(text, "INVALID_RESPONSE", "Showing the original response because translation was incomplete.");
            }
            recordOutcome("AVAILABLE", null);
            return new TranslationResult(restored, text, "TRANSLATED", null);
        } catch (RestClientResponseException ex) {
            String status = statusForHttpCode(ex.getStatusCode().value());
            recordOutcome(status, "Sarvam translation request failed with HTTP " + ex.getStatusCode().value() + ".");
            log.warn("Sarvam translation request failed with HTTP status={}", ex.getStatusCode().value());
            return original(text, status, "Showing the original response because translation is temporarily unavailable.");
        } catch (ResourceAccessException ex) {
            recordOutcome("NETWORK_TIMEOUT", "Sarvam translation could not be reached within the request timeout.");
            log.warn("Sarvam translation request timed out or could not be reached.");
            return original(text, "NETWORK_TIMEOUT", "Showing the original response because translation timed out.");
        } catch (JacksonException ex) {
            recordOutcome("INVALID_RESPONSE", "Sarvam translation returned an unreadable response.");
            log.warn("Sarvam translation response was unreadable.");
            return original(text, "INVALID_RESPONSE", "Showing the original response because translation was incomplete.");
        }
    }

    private static String resolveBaseUrl(NagrikProperties properties) {
        if (properties != null && properties.sarvam() != null
                && properties.sarvam().baseUrl() != null && !properties.sarvam().baseUrl().isBlank()) {
            return properties.sarvam().baseUrl().trim();
        }
        return DEFAULT_BASE_URL;
    }

    private static RestClient buildDefaultRestClient(String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    private static String normalizeMode(String mode) {
        if ("formal".equalsIgnoreCase(mode) || "code-mixed".equalsIgnoreCase(mode)) {
            return mode.toLowerCase(Locale.ROOT);
        }
        return "modern-colloquial";
    }

    private static String statusForHttpCode(int code) {
        if (code == 401 || code == 403) {
            return "AUTH_ERROR";
        }
        if (code == 402 || code == 429) {
            return "QUOTA_EXCEEDED";
        }
        return code >= 500 ? "UNAVAILABLE" : "REQUEST_REJECTED";
    }

    private void recordOutcome(String status, String message) {
        lastStatus.set(status);
        lastMessage.set(message);
        lastCheckedAt.set(Instant.now().toString());
    }

    private TranslationResult original(String text, String status, String notice) {
        return new TranslationResult(text, null, status, notice);
    }

    private ProtectedInput protect(String input) {
        Matcher identifiers = PRIVATE_IDENTIFIER.matcher(input);
        String redacted = identifiers.replaceAll("[REDACTED ID]");
        Matcher matcher = PROTECTED_TEXT.matcher(redacted);
        StringBuilder protectedText = new StringBuilder();
        List<String> tokens = new ArrayList<>();
        int previous = 0;
        while (matcher.find()) {
            String token = "NAGRIK_KEEP_" + tokens.size() + "_TOKEN";
            tokens.add(matcher.group());
            protectedText.append(redacted, previous, matcher.start()).append(token);
            previous = matcher.end();
        }
        protectedText.append(redacted, previous, redacted.length());
        return new ProtectedInput(protectedText.toString(), List.copyOf(tokens));
    }

    private String restore(String translated, List<String> tokens) {
        Matcher matcher = PLACEHOLDER.matcher(translated);
        boolean[] found = new boolean[tokens.size()];
        while (matcher.find()) {
            int index;
            try {
                index = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ex) {
                return null;
            }
            if (index < 0 || index >= tokens.size() || found[index]) {
                return null;
            }
            found[index] = true;
        }
        for (boolean present : found) {
            if (!present) {
                return null;
            }
        }
        String restored = translated;
        for (int i = 0; i < tokens.size(); i++) {
            restored = restored.replace("NAGRIK_KEEP_" + i + "_TOKEN", tokens.get(i));
        }
        return restored;
    }

    private record ProtectedInput(String text, List<String> tokens) {}
}
