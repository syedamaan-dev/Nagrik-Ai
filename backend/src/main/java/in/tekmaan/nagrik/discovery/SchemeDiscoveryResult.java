package in.tekmaan.nagrik.discovery;

import java.time.LocalDate;
import java.util.List;

public record SchemeDiscoveryResult(
        String schemeId,
        String schemeName,
        String department,
        String jurisdiction,
        String schemeLevel,
        String journeyType,
        SchemeMatchStatus status,
        String statusLabel,
        String explanation,
        List<String> matchingFacts,
        List<String> candidateFacts,
        List<String> missingInformation,
        List<String> criteriaNotMatched,
        List<String> officialVerificationReasons,
        List<String> benefits,
        String benefitVerificationStatus,
        List<String> intendedBeneficiaries,
        String applicationProcedure,
        List<String> officialApplicationLinks,
        List<SchemeDocumentRequirement> mandatoryDocuments,
        List<SchemeDocumentRequirement> conditionalDocuments,
        List<String> requiredDocuments,
        List<String> nextActions,
        List<SchemeSource> officialSources,
        String verificationStatus,
        LocalDate lastVerifiedAt
) {}
