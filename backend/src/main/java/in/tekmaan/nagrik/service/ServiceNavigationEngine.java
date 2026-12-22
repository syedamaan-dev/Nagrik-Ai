package in.tekmaan.nagrik.service;

import in.tekmaan.nagrik.discovery.SourceManifest;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ServiceNavigationEngine {

    public ServiceNavigationResult navigate(
            ServiceNavigationDefinition definition,
            SourceManifest manifest,
            LocalDate asOfDate
    ) {
        return navigate(definition, manifest, asOfDate, List.of());
    }

    public ServiceNavigationResult navigate(
            ServiceNavigationDefinition definition,
            SourceManifest manifest,
            LocalDate asOfDate,
            List<CitizenFactEntity> citizenFacts
    ) {
        LocalDate effectiveDate = asOfDate != null ? asOfDate : LocalDate.now();
        List<String> verificationReasons = new ArrayList<>();
        List<String> missingInformation = new ArrayList<>();
        List<String> confirmedFacts = new ArrayList<>();
        List<String> candidateFacts = new ArrayList<>();
        List<ServiceNavigationResult.ServiceSource> sources = new ArrayList<>();
        Map<String, ServiceNavigationResult.ServiceSource> sourceIndex = new LinkedHashMap<>();

        if (definition.lastVerifiedAt() != null
                && definition.lastVerifiedAt().isBefore(effectiveDate.minusDays(30))) {
            verificationReasons.add("Service-pack verification date is older than 30 days.");
        }
        if (manifest == null) {
            verificationReasons.add("The declared source manifest could not be loaded.");
        } else {
            if (manifest.capturedAt() != null
                    && manifest.capturedAt().isBefore(effectiveDate.minusDays(30))) {
                verificationReasons.add("The source manifest capture is older than 30 days.");
            }
            if (definition.lastVerifiedAt() != null
                    && manifest.capturedAt() != null
                    && !definition.lastVerifiedAt().equals(manifest.capturedAt())) {
                verificationReasons.add("Service-pack verification date and source-manifest capture date differ.");
            }
        }

        for (ServiceNavigationDefinition.SourceDefinition source :
                definition.sources() != null
                        ? definition.sources()
                        : List.<ServiceNavigationDefinition.SourceDefinition>of()) {
            String verificationStatus = sourceVerificationStatus(source, manifest);
            ServiceNavigationResult.ServiceSource resultSource =
                    new ServiceNavigationResult.ServiceSource(
                            source.sourceId(),
                            source.title(),
                            source.url(),
                            source.sectionRef(),
                            source.verifiedAt(),
                            verificationStatus
                    );
            sources.add(resultSource);
            sourceIndex.put(source.sourceId(), resultSource);
            if (!"LIVE_CHECKED_200".equals(verificationStatus)) {
                verificationReasons.add(source.sourceId() + ": " + verificationStatus);
            }
        }
        if (sources.isEmpty()) {
            verificationReasons.add("No official source reference is available.");
        }

        Map<String, CitizenFactEntity> factIndex = new LinkedHashMap<>();
        for (CitizenFactEntity fact : citizenFacts != null ? citizenFacts : List.<CitizenFactEntity>of()) {
            factIndex.put(fact.getFactKey(), fact);
        }
        for (String factKey :
                definition.requiredCitizenFacts() != null
                        ? definition.requiredCitizenFacts()
                        : List.<String>of()) {
            CitizenFactEntity fact = factIndex.get(factKey);
            if (fact == null || fact.getState() == FactState.UNOBSERVED) {
                missingInformation.add(factKey);
            } else if (fact.getState() == FactState.CANDIDATE
                    || fact.getState() == FactState.UNCERTAIN) {
                candidateFacts.add(factKey);
                missingInformation.add(factKey);
            } else if (fact.getState() == FactState.CONFLICTING
                    || fact.getState() == FactState.UNSUPPORTED) {
                verificationReasons.add(factKey + " is " + fact.getState());
            } else if (fact.getState() == FactState.CONFIRMED) {
                confirmedFacts.add(factKey);
            } else {
                missingInformation.add(factKey);
            }
        }

        if ("OFFICIAL_ELIGIBILITY_UNAVAILABLE".equals(definition.eligibilityStatus())) {
            verificationReasons.add("Official eligibility criteria are unavailable.");
        }
        if ("OFFICIAL_PROCEDURE_UNAVAILABLE".equals(definition.applicationProcedureStatus())) {
            verificationReasons.add("Official application procedure is unavailable.");
        }

        List<ServiceNavigationResult.ServiceDocumentRequirement> mandatoryDocuments =
                toDocuments(definition.mandatoryDocuments(), sourceIndex);
        List<ServiceNavigationResult.ServiceDocumentRequirement> conditionalDocuments =
                toDocuments(definition.conditionalDocuments(), sourceIndex);

        ServiceNavigationResult.FeeDetails fee = toFee(definition.fee(), sourceIndex);
        ServiceNavigationResult.TimelineDetails timeline =
                toTimeline(definition.timeline(), sourceIndex);

        ServiceNavigationStatus status;
        String explanation;
        if (!verificationReasons.isEmpty()) {
            status = ServiceNavigationStatus.OFFICIAL_VERIFICATION_REQUIRED;
            explanation = "Official verification is required before this service can be used for a consequential decision.";
        } else if (!missingInformation.isEmpty()) {
            status = ServiceNavigationStatus.MORE_INFORMATION_REQUIRED;
            explanation = "Additional citizen information or verified service details are required.";
        } else {
            status = ServiceNavigationStatus.READY_FOR_PREPARATION;
            explanation = "The available source-backed service information is ready for citizen preparation.";
        }

        return new ServiceNavigationResult(
                definition.serviceId(),
                definition.title(),
                definition.department(),
                definition.jurisdiction(),
                definition.serviceCategory(),
                status,
                status.label(),
                explanation,
                confirmedFacts.stream().distinct().toList(),
                candidateFacts.stream().distinct().toList(),
                definition.purpose(),
                definition.eligibilityStatus(),
                definition.eligibilityCriteria() != null
                        ? definition.eligibilityCriteria()
                        : List.of(),
                definition.intendedBeneficiaries() != null
                        ? definition.intendedBeneficiaries()
                        : List.of(),
                definition.applicationChannels() != null
                        ? definition.applicationChannels()
                        : List.of(),
                definition.applicationProcedureStatus(),
                definition.applicationProcedure(),
                definition.officialApplicationLinks() != null
                        ? definition.officialApplicationLinks()
                        : List.of(),
                mandatoryDocuments,
                conditionalDocuments,
                fee,
                timeline,
                missingInformation.stream().distinct().toList(),
                verificationReasons.stream().distinct().toList(),
                sources,
                verificationReasons.isEmpty()
                        ? "SOURCE_MANIFEST_VERIFIED"
                        : "OFFICIAL_VERIFICATION_REQUIRED",
                definition.lastVerifiedAt()
        );
    }

    private List<ServiceNavigationResult.ServiceDocumentRequirement> toDocuments(
            List<ServiceNavigationDefinition.DocumentRequirement> documents,
            Map<String, ServiceNavigationResult.ServiceSource> sourceIndex
    ) {
        if (documents == null) {
            return List.of();
        }
        List<ServiceNavigationResult.ServiceDocumentRequirement> result = new ArrayList<>();
        for (ServiceNavigationDefinition.DocumentRequirement document : documents) {
            ServiceNavigationResult.ServiceSource source =
                    sourceIndex.get(document.sourceId());
            result.add(new ServiceNavigationResult.ServiceDocumentRequirement(
                    document.documentKey(),
                    document.title(),
                    document.requirementType(),
                    document.alternatives() != null
                            ? document.alternatives()
                            : List.of(),
                    document.sourceReference(),
                    document.sourceId(),
                    source != null ? source.url() : null,
                    source != null ? source.verificationStatus() : "SOURCE_NOT_FOUND"
            ));
        }
        return result;
    }

    private ServiceNavigationResult.FeeDetails toFee(
            ServiceNavigationDefinition.FeeDefinition fee,
            Map<String, ServiceNavigationResult.ServiceSource> sourceIndex
    ) {
        if (fee == null) {
            return null;
        }
        ServiceNavigationResult.ServiceSource source = sourceIndex.get(fee.sourceId());
        return new ServiceNavigationResult.FeeDetails(
                fee.status(),
                fee.amount(),
                fee.currency(),
                fee.feeType(),
                fee.sourceReference(),
                fee.sourceId(),
                source != null ? source.url() : null,
                source != null ? source.verificationStatus() : "SOURCE_NOT_FOUND"
        );
    }

    private ServiceNavigationResult.TimelineDetails toTimeline(
            ServiceNavigationDefinition.TimelineDefinition timeline,
            Map<String, ServiceNavigationResult.ServiceSource> sourceIndex
    ) {
        if (timeline == null) {
            return null;
        }
        ServiceNavigationResult.ServiceSource source = sourceIndex.get(timeline.sourceId());
        return new ServiceNavigationResult.TimelineDetails(
                timeline.status(),
                timeline.duration(),
                timeline.unit(),
                timeline.sourceReference(),
                timeline.sourceId(),
                source != null ? source.url() : null,
                source != null ? source.verificationStatus() : "SOURCE_NOT_FOUND"
        );
    }

    private String sourceVerificationStatus(
            ServiceNavigationDefinition.SourceDefinition source,
            SourceManifest manifest
    ) {
        if (manifest == null) {
            return "SOURCE_MANIFEST_REQUIRED";
        }
        SourceManifest.SourceManifestEntry entry = manifest.sources() == null
                ? null
                : manifest.sources().stream()
                .filter(item -> item.sourceId().equals(source.sourceId()))
                .findFirst()
                .orElse(null);
        if (entry == null) {
            return "SOURCE_MANIFEST_ENTRY_MISSING";
        }
        if (entry.url() == null || !entry.url().equals(source.url())) {
            return "SOURCE_MANIFEST_URL_MISMATCH";
        }
        if (entry.httpStatus() != null
                && entry.httpStatus() == 200
                && "LIVE_CHECKED_200".equals(entry.liveCheckStatus())
                && entry.liveCheckedAt() != null
                && !entry.liveCheckedAt().isBlank()) {
            return "LIVE_CHECKED_200";
        }
        if (entry.httpStatus() != null && entry.httpStatus() == 404) {
            return "LIVE_CHECKED_404";
        }
        return "SOURCE_MANIFEST_STATUS_UNKNOWN";
    }
}
