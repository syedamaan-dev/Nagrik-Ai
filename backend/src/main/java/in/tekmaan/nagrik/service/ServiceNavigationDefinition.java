package in.tekmaan.nagrik.service;

import java.time.LocalDate;
import java.util.List;

public record ServiceNavigationDefinition(
        String serviceId,
        String version,
        String title,
        String jurisdiction,
        String department,
        String serviceCategory,
        String publicationStatus,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        LocalDate lastVerifiedAt,
        String sourceManifestPath,
        String purpose,
        List<String> intendedBeneficiaries,
        String eligibilityStatus,
        List<String> eligibilityCriteria,
        List<String> applicationChannels,
        String applicationProcedureStatus,
        String applicationProcedure,
        List<String> officialApplicationLinks,
        List<SourceDefinition> sources,
        List<DocumentRequirement> mandatoryDocuments,
        List<DocumentRequirement> conditionalDocuments,
        FeeDefinition fee,
        TimelineDefinition timeline,
        List<String> discoveryIntents,
        List<String> requiredCitizenFacts,
        List<String> permittedNextActions,
        List<String> unsupportedConditions
) {
    public record SourceDefinition(
            String sourceId,
            String title,
            String url,
            String sectionRef,
            String excerpt,
            String verifiedAt
    ) {}

    public record DocumentRequirement(
            String documentKey,
            String title,
            String requirementType,
            List<String> alternatives,
            String sourceReference,
            String sourceId
    ) {}

    public record FeeDefinition(
            String status,
            String amount,
            String currency,
            String feeType,
            String sourceReference,
            String sourceId
    ) {}

    public record TimelineDefinition(
            String status,
            String duration,
            String unit,
            String sourceReference,
            String sourceId
    ) {}
}
