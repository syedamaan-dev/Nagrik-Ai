package in.tekmaan.nagrik.speech;

import in.tekmaan.nagrik.config.NagrikProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Sarvam AI REST integration using official endpoints:
 * - POST https://api.sarvam.ai/speech-to-text (model: saaras:v4)
 * - POST https://api.sarvam.ai/text-to-speech (model: bulbul:v3)
 *
 * Authentication:
 *   api-subscription-key header (read strictly from backend env var SARVAM_API_KEY).
 *
 * SECURITY & HONESTY INVARIANTS:
 * - Never fabricates transcripts, N-best alternatives, or placeholder audio.
 * - Never exposes SARVAM_API_KEY in frontend responses, URLs, or logs.
 * - Never persists raw citizen audio bytes to disk or database.
 * - Validates audio presence, file size, format, mode, and language before sending upstream.
 */
@Service
public class SarvamSpeechService implements SpeechProvider {

    private static final Logger log = LoggerFactory.getLogger(SarvamSpeechService.class);

    public static final String DEFAULT_BASE_URL = "https://api.sarvam.ai";
    public static final String DEFAULT_STT_MODEL = "saaras:v4";
    public static final String DEFAULT_TTS_MODEL = "bulbul:v3";
    public static final String DEFAULT_TTS_SPEAKER = "shubh";
    public static final int MAX_AUDIO_BYTES = 10 * 1024 * 1024; // 10 MB
    public static final int MAX_TTS_CHARS = 2500; // Sarvam REST limit

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(25);

    private static final Set<String> SUPPORTED_AUDIO_EXTENSIONS = Set.of(
            "wav", "mp3", "aac", "flac", "ogg", "opus", "m4a", "mp4", "aiff", "amr", "wma", "webm"
    );

    private static final Set<String> SUPPORTED_STT_MODES = Set.of(
            "transcribe", "translate", "verbatim", "translit", "codemix"
    );

    private static final Set<String> SUPPORTED_TTS_LANGUAGES = Set.of(
            "en-IN", "hi-IN", "te-IN", "ta-IN", "bn-IN", "mr-IN",
            "kn-IN", "ml-IN", "gu-IN", "pa-IN", "od-IN"
    );

    private final NagrikProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final AtomicReference<String> lastStatus = new AtomicReference<>("KEY_CONFIGURED_NOT_LIVE_PROBED");
    private final AtomicReference<String> lastMessage = new AtomicReference<>(null);

    @Override
    public String getLastStatus() {
        NagrikProperties.Sarvam cfg = properties != null ? properties.sarvam() : null;
        if (cfg == null || !cfg.isConfigured()) {
            return "NOT_CONFIGURED";
        }
        return lastStatus.get();
    }

    @Override
    public String getLastMessage() {
        return lastMessage.get();
    }

    @Autowired
    public SarvamSpeechService(NagrikProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, buildDefaultRestClient(resolveBaseUrl(properties)));
    }

    /**
     * Package-private constructor for deterministic MockRestServiceServer testing.
     */
    SarvamSpeechService(NagrikProperties properties, ObjectMapper objectMapper, RestClient restClient) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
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

    @Override
    public TranscriptionResult transcribe(byte[] audioBytes, String fileName, String languageCode, String mode) {
        NagrikProperties.Sarvam cfg = properties != null ? properties.sarvam() : null;
        String sttModel = (cfg != null && cfg.sttModel() != null && !cfg.sttModel().isBlank())
                ? cfg.sttModel().trim() : DEFAULT_STT_MODEL;
        String safeLang = (languageCode != null && !languageCode.isBlank()) ? languageCode.trim() : "unknown";

        if (cfg == null || !cfg.isConfigured()) {
            return new TranscriptionResult(
                    false,
                    "SARVAM_NOT_CONFIGURED",
                    sttModel,
                    "",
                    "unknown".equals(safeLang) ? "en-IN" : safeLang,
                    List.of(),
                    "SARVAM_API_KEY is not configured. Live speech transcription is disabled; please use text fallback or configure credentials."
            );
        }

        // Validate audio payload before making an external request
        if (audioBytes == null || audioBytes.length == 0) {
            return new TranscriptionResult(
                    false, "INVALID_AUDIO", sttModel, "", safeLang, List.of(),
                    "Uploaded audio file is empty. Please record again or type your message."
            );
        }
        if (audioBytes.length > MAX_AUDIO_BYTES) {
            return new TranscriptionResult(
                    false, "AUDIO_TOO_LARGE", sttModel, "", safeLang, List.of(),
                    "Audio file exceeds the 10 MB limit. Please record a shorter turn (under 30 seconds)."
            );
        }
        String resolvedFileName = (fileName != null && !fileName.isBlank()) ? fileName.trim() : "audio.wav";
        String ext = extractExtension(resolvedFileName);
        if (!ext.isEmpty() && !SUPPORTED_AUDIO_EXTENSIONS.contains(ext)) {
            return new TranscriptionResult(
                    false, "UNSUPPORTED_AUDIO_FORMAT", sttModel, "", safeLang, List.of(),
                    "Unsupported audio format '." + ext + "'. Supported formats: wav, mp3, webm, ogg, m4a, flac."
            );
        }

        String safeMode = (mode != null && SUPPORTED_STT_MODES.contains(mode.trim().toLowerCase(Locale.ROOT)))
                ? mode.trim().toLowerCase(Locale.ROOT)
                : "transcribe";

        try {
            MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
            form.add("file", new ByteArrayResource(audioBytes) {
                @Override
                public String getFilename() {
                    return resolvedFileName;
                }
            });
            form.add("model", sttModel);
            form.add("mode", safeMode);
            form.add("language_code", safeLang);

            String raw = restClient.post()
                    .uri("/speech-to-text")
                    .header("api-subscription-key", cfg.apiKey())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(String.class);

            if (raw == null || raw.isBlank()) {
                return new TranscriptionResult(
                        false, "SARVAM_EMPTY_RESPONSE", sttModel, "", safeLang, List.of(),
                        "Sarvam STT returned an empty response. Please repeat or use text fallback."
                );
            }

            JsonNode root = objectMapper.readTree(raw);
            String transcript = root.path("transcript").asString("").trim();
            String detectedLang = root.path("language_code").asString("unknown".equals(safeLang) ? "en-IN" : safeLang);

            lastStatus.set("AVAILABLE");
            lastMessage.set(null);
            return new TranscriptionResult(
                    true,
                    "SARVAM_AI",
                    sttModel,
                    transcript,
                    detectedLang,
                    List.of(), // Never fabricate N-best alternatives
                    transcript.isEmpty() ? "No speech detected in audio. Please repeat or type your message." : null
            );
        } catch (RestClientResponseException ex) {
            int code = ex.getStatusCode().value();
            String st = mapHttpStatus(code);
            String msg = "Sarvam STT failed: " + categorizeHttpError(code) + ". Please repeat or use text fallback.";
            lastStatus.set(st);
            lastMessage.set(msg);
            log.warn("Sarvam STT request failed with status={} model={}", code, sttModel);
            return new TranscriptionResult(
                    false, "SARVAM_ERROR", sttModel, "", safeLang, List.of(), msg
            );
        } catch (ResourceAccessException ex) {
            String msg = "Sarvam STT timed out or could not be reached. Please repeat or use text fallback.";
            lastStatus.set("NETWORK_TIMEOUT");
            lastMessage.set(msg);
            log.warn("Sarvam STT request timed out or unreachable for model={}", sttModel);
            return new TranscriptionResult(
                    false, "SARVAM_TIMEOUT", sttModel, "", safeLang, List.of(), msg
            );
        } catch (Exception ex) {
            String msg = "Sarvam STT returned an unreadable response. Please repeat or use text fallback.";
            lastStatus.set("UNAVAILABLE");
            lastMessage.set(msg);
            log.warn("Sarvam STT response error ({}) for model={}", ex.getClass().getSimpleName(), sttModel);
            return new TranscriptionResult(
                    false, "SARVAM_ERROR", sttModel, "", safeLang, List.of(), msg
            );
        }
    }

    @Override
    public SynthesisResult synthesize(String text, String languageCode) {
        NagrikProperties.Sarvam cfg = properties != null ? properties.sarvam() : null;
        String ttsModel = (cfg != null && cfg.ttsModel() != null && !cfg.ttsModel().isBlank())
                ? cfg.ttsModel().trim() : DEFAULT_TTS_MODEL;
        String speaker = (cfg != null && cfg.ttsSpeaker() != null && !cfg.ttsSpeaker().isBlank())
                ? cfg.ttsSpeaker().trim() : DEFAULT_TTS_SPEAKER;

        if (cfg == null || !cfg.isConfigured()) {
            return new SynthesisResult(
                    false,
                    "SARVAM_NOT_CONFIGURED",
                    ttsModel,
                    null,
                    "audio/wav",
                    "SARVAM_API_KEY is not configured. TTS audio synthesis is disabled."
            );
        }

        if (text == null || text.isBlank()) {
            return new SynthesisResult(
                    false, "INVALID_TEXT", ttsModel, null, "audio/wav",
                    "Text for speech synthesis must not be empty."
            );
        }

        String resolvedLang = (languageCode != null && !languageCode.isBlank()) ? languageCode.trim() : "en-IN";
        if (!SUPPORTED_TTS_LANGUAGES.contains(resolvedLang)) {
            return new SynthesisResult(
                    false, "UNSUPPORTED_LANGUAGE", ttsModel, null, "audio/wav",
                    "Unsupported TTS language '" + resolvedLang + "'. Supported languages include en-IN, hi-IN, te-IN, ta-IN, bn-IN, mr-IN."
            );
        }

        try {
            String trimmed = text.trim();
            String clipped = trimmed.length() > MAX_TTS_CHARS ? trimmed.substring(0, MAX_TTS_CHARS) : trimmed;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("text", clipped);
            payload.put("language_code", resolvedLang);
            payload.put("model", ttsModel);
            payload.put("speaker", speaker);
            payload.put("output_audio_codec", "wav");

            String raw = restClient.post()
                    .uri("/text-to-speech")
                    .header("api-subscription-key", cfg.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);

            if (raw == null || raw.isBlank()) {
                return new SynthesisResult(
                        false, "SARVAM_EMPTY_RESPONSE", ttsModel, null, "audio/wav",
                        "Sarvam TTS returned an empty response."
                );
            }

            JsonNode root = objectMapper.readTree(raw);
            JsonNode audios = root.path("audios");
            String base64 = audios.isArray() && !audios.isEmpty() ? audios.get(0).asString("") : "";
            if (base64.isBlank()) {
                return new SynthesisResult(
                        false, "SARVAM_AI", ttsModel, null, "audio/wav",
                        "Sarvam TTS returned no audio bytes."
                );
            }

            lastStatus.set("AVAILABLE");
            lastMessage.set(null);
            return new SynthesisResult(
                    true,
                    "SARVAM_AI",
                    ttsModel,
                    base64,
                    "audio/wav",
                    null
            );
        } catch (RestClientResponseException ex) {
            int code = ex.getStatusCode().value();
            String msg = "Sarvam TTS failed: " + categorizeHttpError(code) + ".";
            lastStatus.set(mapHttpStatus(code));
            lastMessage.set(msg);
            log.warn("Sarvam TTS request failed with status={} model={}", code, ttsModel);
            return new SynthesisResult(
                    false, "SARVAM_ERROR", ttsModel, null, "audio/wav", msg
            );
        } catch (ResourceAccessException ex) {
            String msg = "Sarvam TTS timed out or could not be reached.";
            lastStatus.set("NETWORK_TIMEOUT");
            lastMessage.set(msg);
            log.warn("Sarvam TTS request timed out or unreachable for model={}", ttsModel);
            return new SynthesisResult(
                    false, "SARVAM_TIMEOUT", ttsModel, null, "audio/wav", msg
            );
        } catch (Exception ex) {
            String msg = "Sarvam TTS returned an unreadable response.";
            lastStatus.set("UNAVAILABLE");
            lastMessage.set(msg);
            log.warn("Sarvam TTS response error ({}) for model={}", ex.getClass().getSimpleName(), ttsModel);
            return new SynthesisResult(
                    false, "SARVAM_ERROR", ttsModel, null, "audio/wav", msg
            );
        }
    }

    private String mapHttpStatus(int status) {
        return switch (status) {
            case 401 -> "AUTH_ERROR";
            case 403 -> "BILLING_OR_PERMISSION_DENIED";
            case 429 -> "QUOTA_EXCEEDED";
            default -> "UNAVAILABLE";
        };
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String categorizeHttpError(int status) {
        return switch (status) {
            case 400, 422 -> "invalid audio or request parameters (HTTP " + status + ")";
            case 401, 403 -> "authentication rejected (HTTP " + status + ")";
            case 429 -> "rate limit exceeded (HTTP 429)";
            default -> status >= 500 ? "upstream service outage (HTTP " + status + ")" : "HTTP " + status;
        };
    }
}
