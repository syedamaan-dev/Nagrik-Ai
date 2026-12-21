package in.tekmaan.nagrik.speech;

import java.util.List;

public interface SpeechProvider {
    TranscriptionResult transcribe(byte[] audioBytes, String fileName, String languageCode, String mode);
    SynthesisResult synthesize(String text, String languageCode);

    default String getLastStatus() { return "KEY_CONFIGURED_NOT_LIVE_PROBED"; }
    default String getLastMessage() { return null; }

    record TranscriptionResult(
            boolean liveProviderUsed,
            String provider,
            String model,
            String transcript,
            String languageCode,
            List<String> providerAlternatives,
            String notice
    ) {}

    record SynthesisResult(
            boolean liveProviderUsed,
            String provider,
            String model,
            String audioBase64,
            String mimeType,
            String notice
    ) {}
}
