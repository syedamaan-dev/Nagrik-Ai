package in.tekmaan.nagrik.discovery;

import java.util.Map;

public record SchemeDocumentRequirement(
        String documentKey,
        String title,
        boolean mandatory,
        Map<String, String> conditions,
        String applicabilityStatus,
        String sourceReference,
        String sourceId,
        String sourceUrl,
        String verificationStatus
) {}
