package in.tekmaan.nagrik.service;

import java.util.List;

public record ServiceNavigationResponse(
        List<ServiceNavigationResult> results,
        List<String> unsupportedNeeds,
        String notice,
        String disclaimer,
        String jigAuthority
) {}
