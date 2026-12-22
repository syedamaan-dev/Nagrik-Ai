package in.tekmaan.nagrik.discovery;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record SourceManifest(
        String manifestVersion,
        String packKey,
        LocalDate capturedAt,
        List<SourceManifestEntry> sources
) {
    public record SourceManifestEntry(
            String sourceId,
            String url,
            String title,
            Integer httpStatus,
            String verificationStatus,
            String classification,
            String liveCheckedAt,
            String liveCheckMethod,
            String liveCheckStatus,
            String httpMethod,
            Map<String, String> requestParameters
    ) {}
}
