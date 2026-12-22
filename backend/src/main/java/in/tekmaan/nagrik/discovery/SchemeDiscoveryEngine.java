package in.tekmaan.nagrik.discovery;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.journey.JourneySpecDefinition;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class SchemeDiscoveryEngine {

    private enum Applicability {
        APPLICABLE,
        NOT_APPLICABLE,
        UNKNOWN
    }

    public SchemeDiscoveryResult discover(
            JourneySpecDefinition spec,
            List<CitizenFactEntity> citizenFacts,
            LocalDate asOfDate
    ) {
        return discover(spec, citizenFacts, asOfDate, null);
    }

    public SchemeDiscoveryResult discover(
            JourneySpecDefinition spec,
            List<CitizenFactEntity> citizenFacts,
            LocalDate asOfDate,
            SourceManifest manifest
    ) {
        Map<String, CitizenFactEntity> factIndex = new LinkedHashMap<>();
        for (CitizenFactEntity fact : citizenFacts) {
            factIndex.put(fact.getFactKey(), fact);
        }

        List<String> matchingFacts = new ArrayList<>();
        List<String> candidateFacts = new ArrayList<>();
        List<String> missingInformation = new ArrayList<>();
        List<String> criteriaNotMatched = new ArrayList<>();
        List<String> verificationReasons = new ArrayList<>();
        List<String> requiredDocuments = new ArrayList<>();
        List<SchemeDocumentRequirement> mandatoryDocuments = new ArrayList<>();
        List<SchemeDocumentRequirement> conditionalDocuments = new ArrayList<>();
        List<String> nextActions = new ArrayList<>();
        List<SchemeSource> sources = new ArrayList<>();
        Map<String, SchemeSource> sourceIndex = new LinkedHashMap<>();

        LocalDate effectiveDate = asOfDate != null ? asOfDate : LocalDate.now();
        if (spec.isExpired(effectiveDate)) {
            verificationReasons.add("The service pack expired on " + spec.effectiveTo() + ".");
        }
        if (spec.isNotYetEffective(effectiveDate)) {
            verificationReasons.add("The service pack becomes effective on " + spec.effectiveFrom() + ".");
        }
        if (spec.lastVerifiedAt() != null
                && spec.lastVerifiedAt().isBefore(effectiveDate.minusDays(30))) {
            verificationReasons.add("The service pack verification date is older than 30 days.");
        }

        if (spec.sourceManifestPath() == null || spec.sourceManifestPath().isBlank()) {
            verificationReasons.add("A source manifest path is not declared.");
        }
        if (manifest == null) {
            verificationReasons.add("The declared source manifest could not be loaded.");
        } else {
            if (manifest.capturedAt() != null
                    && manifest.capturedAt().isBefore(effectiveDate.minusDays(30))) {
                verificationReasons.add("The source manifest capture is older than 30 days.");
            }
            if (spec.lastVerifiedAt() != null
                    && manifest.capturedAt() != null
                    && !spec.lastVerifiedAt().equals(manifest.capturedAt())) {
                verificationReasons.add("Service-pack verification date and source-manifest capture date differ.");
            }
        }

        for (JourneySpecDefinition.SourceDefinition source :
                spec.sources() != null ? spec.sources() : List.<JourneySpecDefinition.SourceDefinition>of()) {
            String sourceStatus = sourceVerificationStatus(source, manifest);
            SchemeSource resultSource = new SchemeSource(
                    source.sourceId(),
                    source.title(),
                    source.url(),
                    source.sectionRef(),
                    source.verifiedAt(),
                    sourceStatus
            );
            sources.add(resultSource);
            sourceIndex.put(source.sourceId(), resultSource);
            if (!"MANIFEST_CAPTURED_200_NOT_LIVE".equals(sourceStatus)) {
                verificationReasons.add(source.sourceId() + ": " + sourceStatus);
            } else {
                verificationReasons.add(source.sourceId()
                        + ": manifest-captured 200 status is historical; live accessibility was not checked.");
            }
        }
        if (sources.isEmpty()) {
            verificationReasons.add("No official source reference is available.");
        }

        for (JourneySpecDefinition.FactDefinition definition :
                spec.facts() != null ? spec.facts() : List.<JourneySpecDefinition.FactDefinition>of()) {
            if (!definition.critical()) {
                continue;
            }
            Applicability applicability = evaluateConditions(
                    definition.applicableWhen(),
                    factIndex,
                    missingInformation,
                    verificationReasons
            );
            if (applicability == Applicability.NOT_APPLICABLE) {
                continue;
            }
            if (applicability == Applicability.UNKNOWN) {
                missingInformation.add(definition.factKey());
                continue;
            }

            CitizenFactEntity fact = factIndex.get(definition.factKey());
            if (fact == null || fact.getState() == FactState.UNOBSERVED) {
                missingInformation.add(definition.factKey());
                continue;
            }
            if (fact.getState() == FactState.CANDIDATE
                    || fact.getState() == FactState.UNCERTAIN) {
                candidateFacts.add(definition.factKey());
                missingInformation.add(definition.factKey());
                continue;
            }
            if (fact.getState() == FactState.CONFLICTING
                    || fact.getState() == FactState.UNSUPPORTED) {
                verificationReasons.add(definition.factKey() + " is " + fact.getState());
                continue;
            }
            if (fact.getState() != FactState.CONFIRMED
                    && fact.getState() != FactState.NOT_APPLICABLE) {
                missingInformation.add(definition.factKey());
                continue;
            }
            if (fact.getFactValue() == null || fact.getFactValue().isBlank()) {
                missingInformation.add(definition.factKey());
                continue;
            }

            List<String> allowedValues = definition.allowedValues();
            if (allowedValues == null || allowedValues.isEmpty()) {
                verificationReasons.add(definition.factKey()
                        + " has no verified comparison criteria in the service pack.");
                continue;
            }
            String normalizedValue = fact.getFactValue().trim().toUpperCase(Locale.ROOT);
            boolean matches = allowedValues.stream()
                    .anyMatch(value -> value.equalsIgnoreCase(normalizedValue));
            if (matches) {
                matchingFacts.add(definition.factKey() + "=" + fact.getFactValue());
            } else {
                criteriaNotMatched.add(definition.factKey() + "=" + fact.getFactValue());
            }
        }

        for (JourneySpecDefinition.RuleDefinition rule :
                spec.rules() != null ? spec.rules() : List.<JourneySpecDefinition.RuleDefinition>of()) {
            Applicability applicability = evaluateConditions(
                    rule.whenFactsMatch(),
                    factIndex,
                    missingInformation,
                    verificationReasons
            );
            if (applicability != Applicability.APPLICABLE) {
                continue;
            }
            if (rule.effectiveStatus() != JourneySpecDefinition.RuleStatus.ACTIVE) {
                verificationReasons.add(rule.ruleKey() + " is " + rule.effectiveStatus());
            }
        }

        for (JourneySpecDefinition.DocumentRequirement document :
                spec.requiredDocuments() != null
                        ? spec.requiredDocuments()
                        : List.<JourneySpecDefinition.DocumentRequirement>of()) {
            Applicability applicability = evaluateConditions(
                    document.appliesWhen(),
                    factIndex,
                    missingInformation,
                    verificationReasons
            );
            String applicabilityStatus = switch (applicability) {
                case APPLICABLE -> "APPLICABLE";
                case NOT_APPLICABLE -> "NOT_APPLICABLE";
                case UNKNOWN -> "MORE_INFORMATION_REQUIRED";
            };
            SchemeSource source = sourceIndex.get(document.sourceId());
            SchemeDocumentRequirement requirement = new SchemeDocumentRequirement(
                    document.documentKey(),
                    document.title(),
                    document.mandatory(),
                    document.appliesWhen() != null ? document.appliesWhen() : Map.of(),
                    applicabilityStatus,
                    document.sourceReference(),
                    document.sourceId(),
                    source != null ? source.url() : null,
                    source != null ? source.verificationStatus() : "SOURCE_NOT_FOUND"
            );
            if (document.mandatory()) {
                mandatoryDocuments.add(requirement);
                if (applicability == Applicability.APPLICABLE
                        && document.effectiveStatus() == JourneySpecDefinition.RuleStatus.ACTIVE) {
                    requiredDocuments.add(document.title());
                }
            } else {
                conditionalDocuments.add(requirement);
            }
            if (document.effectiveStatus() != JourneySpecDefinition.RuleStatus.ACTIVE) {
                verificationReasons.add(document.documentKey() + " requirement is "
                        + document.effectiveStatus());
            }
        }

        if (spec.permittedNextActions() != null) {
            nextActions.addAll(spec.permittedNextActions());
        }

        SchemeMatchStatus status;
        String explanation;
        if (!verificationReasons.isEmpty()) {
            status = SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED;
            explanation = "Official verification is required before this result can be used for a consequential decision.";
        } else if (!criteriaNotMatched.isEmpty()) {
            status = SchemeMatchStatus.CRITERIA_NOT_MATCHED;
            explanation = "Confirmed citizen facts do not match the available verified criteria.";
        } else if (!missingInformation.isEmpty()) {
            status = SchemeMatchStatus.MORE_INFORMATION_REQUIRED;
            explanation = "Confirmed citizen information is still needed before a potential match can be assessed.";
        } else {
            status = SchemeMatchStatus.POTENTIAL_MATCH;
            explanation = "Confirmed citizen facts match the available verified criteria. This is a potential match, not an eligibility decision.";
        }

        List<String> benefits = verifiedValues(
                spec.benefits(),
                spec.benefitSourceIds(),
                sourceIndex
        );
        List<String> intendedBeneficiaries = verifiedValues(
                spec.intendedBeneficiaries(),
                spec.intendedBeneficiarySourceIds(),
                sourceIndex
        );
        String applicationProcedure = verifiedText(
                spec.applicationProcedure(),
                spec.applicationProcedureSourceIds(),
                sourceIndex
        );
        List<String> officialApplicationLinks = verifiedValues(
                spec.officialApplicationLinks(),
                spec.officialApplicationLinkSourceIds(),
                sourceIndex
        );

        return new SchemeDiscoveryResult(
                spec.journeyKey(),
                spec.title(),
                spec.department(),
                spec.jurisdiction(),
                schemeLevel(spec.jurisdiction()),
                spec.journeyType(),
                status,
                status.label(),
                explanation,
                List.copyOf(matchingFacts),
                List.copyOf(candidateFacts),
                deduplicate(missingInformation),
                List.copyOf(criteriaNotMatched),
                deduplicate(verificationReasons),
                benefits,
                benefits.isEmpty() ? "NOT_VERIFIED" : "SOURCE_MANIFEST_VERIFIED_NOT_LIVE",
                intendedBeneficiaries,
                applicationProcedure,
                officialApplicationLinks,
                List.copyOf(mandatoryDocuments),
                List.copyOf(conditionalDocuments),
                List.copyOf(requiredDocuments),
                List.copyOf(nextActions),
                List.copyOf(sources),
                verificationReasons.isEmpty()
                        ? "SOURCE_MANIFEST_VERIFIED_NOT_LIVE"
                        : "OFFICIAL_VERIFICATION_REQUIRED",
                spec.lastVerifiedAt()
        );
    }

    private Applicability evaluateConditions(
            Map<String, String> conditions,
            Map<String, CitizenFactEntity> factIndex,
            List<String> missingInformation,
            List<String> verificationReasons
    ) {
        if (conditions == null || conditions.isEmpty()) {
            return Applicability.APPLICABLE;
        }
        boolean unknown = false;
        for (Map.Entry<String, String> condition : conditions.entrySet()) {
            CitizenFactEntity fact = factIndex.get(condition.getKey());
            if (fact == null || fact.getState() == FactState.UNOBSERVED) {
                missingInformation.add(condition.getKey());
                unknown = true;
                continue;
            }
            if (fact.getState() == FactState.CANDIDATE
                    || fact.getState() == FactState.UNCERTAIN) {
                missingInformation.add(condition.getKey());
                unknown = true;
                continue;
            }
            if (fact.getState() == FactState.CONFLICTING
                    || fact.getState() == FactState.UNSUPPORTED) {
                verificationReasons.add(condition.getKey() + " is " + fact.getState());
                unknown = true;
                continue;
            }
            if (fact.getState() == FactState.NOT_APPLICABLE) {
                return Applicability.NOT_APPLICABLE;
            }
            if (fact.getState() != FactState.CONFIRMED
                    || fact.getFactValue() == null
                    || !condition.getValue().equalsIgnoreCase(fact.getFactValue())) {
                return Applicability.NOT_APPLICABLE;
            }
        }
        return unknown ? Applicability.UNKNOWN : Applicability.APPLICABLE;
    }

    private String sourceVerificationStatus(
            JourneySpecDefinition.SourceDefinition source,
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
        if (entry.httpStatus() != null && entry.httpStatus() == 404) {
            return "MANIFEST_CAPTURED_404";
        }
        if (entry.httpStatus() != null && entry.httpStatus() == 200) {
            return "MANIFEST_CAPTURED_200_NOT_LIVE";
        }
        return "MANIFEST_CAPTURED_STATUS_UNKNOWN";
    }

    private List<String> verifiedValues(
            List<String> values,
            List<String> sourceIds,
            Map<String, SchemeSource> sourceIndex
    ) {
        if (values == null || values.isEmpty() || sourceIds == null || sourceIds.isEmpty()) {
            return List.of();
        }
        boolean supported = sourceIds.stream()
                .map(sourceIndex::get)
                .allMatch(source -> source != null
                        && "MANIFEST_CAPTURED_200_NOT_LIVE"
                        .equals(source.verificationStatus()));
        return supported ? List.copyOf(values) : List.of();
    }

    private String verifiedText(
            String text,
            List<String> sourceIds,
            Map<String, SchemeSource> sourceIndex
    ) {
        if (text == null || text.isBlank() || sourceIds == null || sourceIds.isEmpty()) {
            return null;
        }
        boolean supported = sourceIds.stream()
                .map(sourceIndex::get)
                .allMatch(source -> source != null
                        && "MANIFEST_CAPTURED_200_NOT_LIVE"
                        .equals(source.verificationStatus()));
        return supported ? text : null;
    }

    private List<String> deduplicate(List<String> values) {
        return values.stream().distinct().toList();
    }

    private String schemeLevel(String jurisdiction) {
        if (jurisdiction == null) {
            return "UNVERIFIED";
        }
        String normalized = jurisdiction.toUpperCase(Locale.ROOT);
        if (normalized.contains("CENTRAL") || normalized.contains("NATIONAL")) {
            return "CENTRAL";
        }
        if (normalized.contains("STATE") || normalized.contains("TELANGANA")) {
            return "STATE";
        }
        return "UNVERIFIED";
    }
}
