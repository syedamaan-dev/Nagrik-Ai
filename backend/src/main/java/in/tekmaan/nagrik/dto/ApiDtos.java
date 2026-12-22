package in.tekmaan.nagrik.dto;

import in.tekmaan.nagrik.facts.FactState;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ApiDtos {

    private ApiDtos() {}

    public record CreateSessionRequest(
            String preferredLanguage,
            String channel,
            String citizenDisplayName,
            String packKey,
            Integer packVersion
    ) {
        public CreateSessionRequest(String preferredLanguage, String channel, String citizenDisplayName) {
            this(preferredLanguage, channel, citizenDisplayName, null, null);
        }
    }

    public record UpdatePreferredLanguageRequest(
            @NotBlank(message = "Preferred language is required")
            String preferredLanguage
    ) {}

    public record TextTurnRequest(
            @NotBlank(message = "Message text is required")
            String text,
            String languageCode
    ) {}

    public record TextTurnWithSessionRequest(
            @NotNull(message = "Session ID is required")
            UUID sessionId,
            @NotBlank(message = "Message text is required")
            String text,
            String languageCode
    ) {}

    public record UpdateFactRequest(
            String value,
            @NotNull(message = "Fact state is required")
            FactState state,
            String reason
    ) {}

    public record ConfirmFactRequest(
            String value,
            String reason
    ) {}

    public record CorrectFactRequest(
            @NotBlank(message = "Corrected value is required")
            String value,
            String reason
    ) {}

    public record ClarificationAnswerRequest(
            @NotBlank(message = "Fact key is required")
            String factKey,
            @NotBlank(message = "Selected value is required")
            String answerValue,
            String reason
    ) {}

    public record ClarificationAnswerByIdRequest(
            @NotBlank(message = "Answer value is required")
            String answerValue,
            String reason
    ) {}

    public record CandidateFactInput(
            String value,
            FactState state,
            List<String> candidateValues
    ) {}

    public record EvaluateJourneyRequest(
            String journeyKey,
            UUID sessionId,
            Map<String, CandidateFactInput> facts
    ) {}

    public record TtsRequest(
            @NotBlank(message = "Text is required")
            String text,
            String languageCode
    ) {}

    public record CreateServicePackRequest(
            @NotBlank String packKey,
            int version,
            @NotBlank String name,
            String description,
            String serviceCategory,
            boolean synthetic,
            String approvalStatus,
            String sourceAuthority
    ) {}
}
