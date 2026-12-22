package in.tekmaan.nagrik.controller;

import in.tekmaan.nagrik.config.NagrikProperties;
import in.tekmaan.nagrik.gemini.GeminiSemanticService;
import in.tekmaan.nagrik.speech.SpeechProvider;
import in.tekmaan.nagrik.translation.SarvamTranslationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final NagrikProperties properties;
    private final JdbcClient jdbcClient;
    private final GeminiSemanticService geminiService;
    private final SpeechProvider speechProvider;
    private final SarvamTranslationService translationService;

    public HealthController(
            NagrikProperties properties,
            JdbcClient jdbcClient,
            GeminiSemanticService geminiService,
            SpeechProvider speechProvider,
            SarvamTranslationService translationService
    ) {
        this.properties = properties;
        this.jdbcClient = jdbcClient;
        this.geminiService = geminiService;
        this.speechProvider = speechProvider;
        this.translationService = translationService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        boolean dbConnected = checkDatabaseConnectivity();
        boolean sarvamConfigured = properties.sarvam() != null && properties.sarvam().isConfigured();
        boolean geminiConfigured = properties.gemini() != null && properties.gemini().isConfigured();

        Map<String, Object> integrations = new LinkedHashMap<>();
        integrations.put("postgresqlConnected", dbConnected);
        integrations.put("sarvamConfigured", sarvamConfigured);
        integrations.put("sarvamStatus", speechProvider.getLastStatus());
        if (speechProvider.getLastMessage() != null) {
            integrations.put("sarvamMessage", speechProvider.getLastMessage());
        }
        integrations.put("sarvamTranslationStatus", translationService.getLastStatus());
        if (translationService.getLastMessage() != null) {
            integrations.put("sarvamTranslationMessage", translationService.getLastMessage());
        }
        if (translationService.getLastCheckedAt() != null) {
            integrations.put("sarvamTranslationLastCheckedAt", translationService.getLastCheckedAt());
        }
        integrations.put("geminiConfigured", geminiConfigured);
        integrations.put("geminiStatus", geminiService.getLastStatus());
        if (geminiService.getLastMessage() != null) {
            integrations.put("geminiMessage", geminiService.getLastMessage());
        }
        if (geminiService.getLastCheckedAt() != null) {
            integrations.put("geminiLastCheckedAt", geminiService.getLastCheckedAt());
        }

        return Map.of(
                "status", dbConnected ? "UP" : "DEGRADED",
                "service", "nagrik-backend",
                "team", "TEAM TEKMAAN",
                "persistence", "SPRING_JDBC_CLIENT",
                "timestamp", Instant.now().toString(),
                "integrations", integrations
        );
    }

    private boolean checkDatabaseConnectivity() {
        try {
            Integer result = jdbcClient.sql("SELECT 1").query(Integer.class).single();
            return Integer.valueOf(1).equals(result);
        } catch (DataAccessException ex) {
            log.warn("PostgreSQL health check failed", ex);
            return false;
        }
    }
}
