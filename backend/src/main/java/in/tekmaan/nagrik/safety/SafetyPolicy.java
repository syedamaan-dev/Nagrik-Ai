package in.tekmaan.nagrik.safety;

import java.util.List;
import java.util.Locale;

/**
 * Deterministic safety guardrails ensuring NAGRIK never claims official eligibility,
 * never submits real applications, and explicitly refuses unsupported requests.
 */
public final class SafetyPolicy {

    public static final String STANDARD_DISCLAIMER =
            "NAGRIK is a service-readiness preparation assistant and NOT an official government portal. "
                    + "It does not make official eligibility decisions or submit real applications. "
                    + "Synthetic demo rules are for development testing only until an EY-approved service pack is loaded.";

    private static final List<String> UNSUPPORTED_INTENT_KEYWORDS = List.of(
            "submit application now",
            "approve my eligibility",
            "guarantee approval",
            "bypass verification",
            "fake document",
            "forge"
    );

    private SafetyPolicy() {}

    public static boolean containsUnsupportedRequest(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        return UNSUPPORTED_INTENT_KEYWORDS.stream().anyMatch(normalized::contains);
    }

    public static String unsupportedRefusalMessage() {
        return "I cannot submit official government applications, guarantee or decide official eligibility, "
                + "or assist with bypassing verification. I can help you prepare a verified checklist, "
                + "review source-backed requirements, or connect you to a human referral pathway.";
    }
}
