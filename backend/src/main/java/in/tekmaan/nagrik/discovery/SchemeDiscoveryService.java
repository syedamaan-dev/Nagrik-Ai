package in.tekmaan.nagrik.discovery;

import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.journey.JourneySpecDefinition;
import in.tekmaan.nagrik.journey.ServicePackLoaderService;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.repository.CitizenFactRepository;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class SchemeDiscoveryService {

    private final ServicePackRepository packRepository;
    private final CitizenFactRepository factRepository;
    private final ServicePackLoaderService packLoader;
    private final SchemeDiscoveryEngine engine;
    private final SourceManifestService sourceManifestService;

    public SchemeDiscoveryService(
            ServicePackRepository packRepository,
            CitizenFactRepository factRepository,
            ServicePackLoaderService packLoader,
            SchemeDiscoveryEngine engine,
            SourceManifestService sourceManifestService
    ) {
        this.packRepository = packRepository;
        this.factRepository = factRepository;
        this.packLoader = packLoader;
        this.engine = engine;
        this.sourceManifestService = sourceManifestService;
    }

    public SchemeDiscoveryResponse discover(UUID sessionId) {
        List<CitizenFactEntity> facts =
                factRepository.findBySessionIdOrderByFactKeyAsc(sessionId);
        List<SchemeDiscoveryResult> results = new ArrayList<>();
        List<String> requestedIntents = requestedIntents(facts);

        for (ServicePackEntity pack :
                packRepository.findByPublicationStatus("PUBLISHED")) {
            if (pack.isSynthetic() || !"APPROVED".equals(pack.getApprovalStatus())) {
                continue;
            }
            if ("STANDALONE_SERVICE".equals(pack.getJourneyType())) {
                continue;
            }
            if (pack.getSpecJson() == null || pack.getSpecJson().isBlank()) {
                results.add(unavailableResult(pack, "The published service pack has no spec JSON."));
                continue;
            }

            try {
                JourneySpecDefinition spec = packLoader.parseAndValidate(pack.getSpecJson());
                if (!isRelevant(spec, requestedIntents)) {
                    continue;
                }
                SourceManifest manifest =
                        sourceManifestService.load(spec.sourceManifestPath());
                results.add(engine.discover(spec, facts, LocalDate.now(), manifest));
            } catch (ApiException ex) {
                results.add(unavailableResult(pack,
                        "The published service pack could not be parsed or validated."));
            }
        }

        results.sort(Comparator.comparing(SchemeDiscoveryResult::schemeName));
        String notice = results.isEmpty()
                ? "No approved, source-grounded government scheme packs are available."
                : "";
        return new SchemeDiscoveryResponse(
                List.copyOf(results),
                notice,
                "NAGRIK does not make official eligibility decisions or guarantee benefits.",
                "The deterministic Journey-Impact Gate remains the final authority for consequential decisions."
        );
    }

    private SchemeDiscoveryResult unavailableResult(ServicePackEntity pack, String reason) {
        return new SchemeDiscoveryResult(
                pack.getPackKey(),
                pack.getName(),
                pack.getDepartment(),
                pack.getJurisdiction(),
                "UNVERIFIED",
                pack.getJourneyType(),
                SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED,
                SchemeMatchStatus.OFFICIAL_VERIFICATION_REQUIRED.label(),
                reason,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(reason),
                List.of(),
                "NOT_VERIFIED",
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                "OFFICIAL_VERIFICATION_REQUIRED",
                pack.getLastVerifiedAt()
        );
    }

    private List<String> requestedIntents(List<CitizenFactEntity> facts) {
        List<String> intents = new ArrayList<>();
        for (CitizenFactEntity fact : facts) {
            if ("active_citizen_need".equals(fact.getFactKey())
                    && fact.getState() == in.tekmaan.nagrik.facts.FactState.CONFIRMED
                    && fact.getFactValue() != null) {
                intents.add(fact.getFactValue());
            }
            if (fact.getState() == in.tekmaan.nagrik.facts.FactState.CANDIDATE
                    && "YES".equalsIgnoreCase(fact.getFactValue())) {
                switch (fact.getFactKey()) {
                    case "citizen_need_scholarship" -> intents.add("SCHOLARSHIP");
                    case "citizen_need_financial_assistance" -> intents.add("FINANCIAL_ASSISTANCE");
                    case "citizen_need_income_certificate" -> intents.add("INCOME_CERTIFICATE");
                    case "citizen_need_unknown" -> intents.add("UNKNOWN");
                    default -> {
                    }
                }
            }
        }
        return intents.stream().distinct().toList();
    }

    private boolean isRelevant(JourneySpecDefinition spec, List<String> requestedIntents) {
        if (requestedIntents.isEmpty()) {
            return false;
        }
        List<String> supported = spec.discoveryIntents() != null
                ? spec.discoveryIntents()
                : List.of();
        return requestedIntents.stream().anyMatch(supported::contains);
    }
}
