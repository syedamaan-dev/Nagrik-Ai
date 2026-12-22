package in.tekmaan.nagrik.discovery;

import java.util.List;

public record SchemeDiscoveryResponse(
        List<SchemeDiscoveryResult> results,
        String notice,
        String disclaimer,
        String jigAuthority
) {}
