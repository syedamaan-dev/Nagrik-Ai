package in.tekmaan.nagrik.service;

import java.time.LocalDate;
import java.util.List;

public record ServiceNavigationResult(
        String serviceId,
        String serviceName,
        String department,
        String jurisdiction,
        String serviceCategory,
        ServiceNavigationStatus status,
        String statusLabel,
        String explanation,
        List<String> confirmedFacts,
        List<String> candidateFacts,
        String purpose,
        String eligibilityStatus,
        List<String> eligibilityCriteria,
        List<String> intendedBeneficiaries,
        List<String> applicationChannels,
        String applicationProcedureStatus,
        String applicationProcedure,
        List<String> officialApplicationLinks,
        List<ServiceDocumentRequirement> mandatoryDocuments,
        List<ServiceDocumentRequirement> conditionalDocuments,
        FeeDetails fee,
        TimelineDetails timeline,
        List<String> missingInformation,
        List<String> officialVerificationReasons,
        List<ServiceSource> officialSources,
        String verificationStatus,
        LocalDate lastVerifiedAt
) {
    public record ServiceDocumentRequirement(
            String documentKey,
            String title,
            String requirementType,
            List<String> alternatives,
            String sourceReference,
            String sourceId,
            String sourceUrl,
            String verificationStatus
    ) {}

    public record FeeDetails(
            String status,
            String amount,
            String currency,
            String feeType,
            String sourceReference,
            String sourceId,
            String sourceUrl,
            String verificationStatus
    ) {}

    public record TimelineDetails(
            String status,
            String duration,
            String unit,
            String sourceReference,
            String sourceId,
            String sourceUrl,
            String verificationStatus
    ) {}

    public record ServiceSource(
            String sourceId,
            String title,
            String url,
            String sectionRef,
            String verifiedAt,
            String verificationStatus
    ) {}
}
