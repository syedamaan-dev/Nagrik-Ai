package in.tekmaan.nagrik.conversation;

import java.util.List;

public record ClarificationPlan(
        String factKey,
        String questionText,
        List<String> options,
        String impactSummary
) {}
