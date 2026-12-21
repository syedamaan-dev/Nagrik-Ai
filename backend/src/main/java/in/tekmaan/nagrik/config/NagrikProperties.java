package in.tekmaan.nagrik.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "nagrik")
public record NagrikProperties(
        Cors cors,
        Admin admin,
        Sarvam sarvam,
        Gemini gemini,
        Packs packs
) {
    @ConstructorBinding
    public NagrikProperties {}

    /**
     * Backward-compatible 4-arg constructor (defaults allowSyntheticDev=false).
     */
    public NagrikProperties(Cors cors, Admin admin, Sarvam sarvam, Gemini gemini) {
        this(cors, admin, sarvam, gemini, new Packs(false));
    }

    public record Cors(String allowedOrigins) {}
    public record Admin(String apiKey, boolean devEnabled) {}
    public record Packs(boolean allowSyntheticDev, String defaultPackKey) {
        @ConstructorBinding
        public Packs {}

        public Packs(boolean allowSyntheticDev) {
            this(allowSyntheticDev, null);
        }
    }
    public record Sarvam(String apiKey, String baseUrl, String sttModel, String ttsModel, String ttsSpeaker) {
        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
    public record Gemini(String apiKey, String baseUrl, String model) {
        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
