package in.tekmaan.nagrik.discovery;

public record SchemeSource(
        String sourceId,
        String title,
        String url,
        String sectionRef,
        String verifiedAt,
        String verificationStatus
) {}
