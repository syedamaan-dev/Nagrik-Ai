package in.tekmaan.nagrik.service;

import in.tekmaan.nagrik.discovery.SourceManifest;
import in.tekmaan.nagrik.discovery.SourceManifestService;
import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.facts.FactState;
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
public class ServiceNavigationService {

    private final ServicePackRepository packRepository;
    private final CitizenFactRepository factRepository;
    private final ServiceNavigationLoaderService loader;
    private final ServiceNavigationEngine engine;
    private final SourceManifestService sourceManifestService;

    public ServiceNavigationService(
            ServicePackRepository packRepository,
            CitizenFactRepository factRepository,
            ServiceNavigationLoaderService loader,
            ServiceNavigationEngine engine,
            SourceManifestService sourceManifestService
    ) {
        this.packRepository = packRepository;
        this.factRepository = factRepository;
        this.loader = loader;
        this.engine = engine;
        this.sourceManifestService = sourceManifestService;
    }

    public ServiceNavigationResponse navigate(UUID sessionId) {
        List<CitizenFactEntity> facts =
                factRepository.findBySessionIdOrderByFactKeyAsc(sessionId);
        List<String> requestedIntents = requestedIntents(facts);
        List<ServiceNavigationResult> results = new ArrayList<>();

        for (ServicePackEntity pack :
                packRepository.findByPublicationStatus("PUBLISHED")) {
            if (pack.isSynthetic() || !"APPROVED".equals(pack.getApprovalStatus())) {
                continue;
            }
            if (pack.getSpecJson() == null || pack.getSpecJson().isBlank()) {
                continue;
            }
            try {
                ServiceNavigationDefinition definition =
                        loader.parseAndValidate(pack.getSpecJson());
                if (!isRelevant(definition, requestedIntents)) {
                    continue;
                }
                SourceManifest manifest =
                        sourceManifestService.load(definition.sourceManifestPath());
                results.add(engine.navigate(definition, manifest, LocalDate.now(), facts));
            } catch (ApiException ex) {
                continue;
            }
        }

        results.sort(Comparator.comparing(ServiceNavigationResult::serviceName));
        List<String> unsupportedNeeds = requestedIntents.stream()
                .filter(intent -> "UNKNOWN".equals(intent))
                .toList();
        String notice = results.isEmpty()
                ? "No approved, source-grounded standalone government service is relevant to this request."
                : "";
        return new ServiceNavigationResponse(
                List.copyOf(results),
                unsupportedNeeds,
                notice,
                "NAGRIK does not make official eligibility decisions or submit applications.",
                "The deterministic Journey-Impact Gate remains the final authority for consequential decisions."
        );
    }

    private List<String> requestedIntents(List<CitizenFactEntity> facts) {
        List<String> intents = new ArrayList<>();
        for (CitizenFactEntity fact : facts) {
            if (fact.getState() == FactState.CANDIDATE
                    && "YES".equalsIgnoreCase(fact.getFactValue())) {
                switch (fact.getFactKey()) {
                    case "citizen_need_income_certificate" -> intents.add("INCOME_CERTIFICATE");
                    case "citizen_need_unknown" -> intents.add("UNKNOWN");
                    default -> {
                    }
                }
            }
            if ("active_citizen_need".equals(fact.getFactKey())
                    && fact.getState() == FactState.CONFIRMED
                    && fact.getFactValue() != null) {
                intents.add(fact.getFactValue());
            }
        }
        return intents.stream().distinct().toList();
    }

    private boolean isRelevant(
            ServiceNavigationDefinition definition,
            List<String> requestedIntents
    ) {
        if (requestedIntents.isEmpty()) {
            return false;
        }
        List<String> supported = definition.discoveryIntents() != null
                ? definition.discoveryIntents()
                : List.of();
        return requestedIntents.stream().anyMatch(supported::contains);
    }
}
