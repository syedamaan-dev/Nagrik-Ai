package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.config.NagrikProperties;
import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime loader, validator, publisher, and rollback manager for versioned
 * NAGRIK service packs stored in PostgreSQL via Spring JdbcClient.
 */
@Service
public class ServicePackLoaderService {

    public record LoadedServicePack(
            ServicePackEntity entity,
            JourneySpecDefinition spec,
            boolean expired,
            boolean stale
    ) {}

    public record VersionComparison(
            String packKey,
            int fromVersion,
            int toVersion,
            List<String> addedFacts,
            List<String> removedFacts,
            List<String> addedRules,
            List<String> removedRules,
            List<String> addedDocuments,
            List<String> removedDocuments
    ) {}

    private final ServicePackRepository packRepository;
    private final ObjectMapper objectMapper;
    private final NagrikProperties properties;
    private final Map<String, JourneySpecDefinition> parsedSpecs = new ConcurrentHashMap<>();

    public ServicePackLoaderService(
            ServicePackRepository packRepository,
            ObjectMapper objectMapper,
            NagrikProperties properties
    ) {
        this.packRepository = packRepository;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    /**
     * Deserializes a JSON spec and validates all required metadata, uniqueness constraints,
     * fact/rule/document/workflow references, and source references.
     */
    public JourneySpecDefinition parseAndValidate(String specJson) {
        if (specJson == null || specJson.isBlank()) {
            throw invalidPack("Service-pack specJson must not be empty.");
        }
        JourneySpecDefinition spec;
        try {
            spec = objectMapper.readValue(specJson, JourneySpecDefinition.class);
        } catch (Exception ex) {
            throw invalidPack("Malformed service-pack JSON: " + ex.getMessage());
        }
        validateSpec(spec);
        return spec;
    }

    public void validateSpec(JourneySpecDefinition spec) {
        if (spec == null) {
            throw invalidPack("Service-pack definition is null.");
        }
        if (isBlank(spec.journeyKey())) {
            throw invalidPack("Service-pack journeyKey is required.");
        }
        if (isBlank(spec.version())) {
            throw invalidPack("Service-pack version is required.");
        }
        if (isBlank(spec.title())) {
            throw invalidPack("Service-pack title is required.");
        }
        if (spec.facts() == null || spec.facts().isEmpty()) {
            throw invalidPack("Service-pack must define at least one fact.");
        }
        if (spec.workflowNodes() == null || spec.workflowNodes().isEmpty()) {
            throw invalidPack("Service-pack must define at least one workflow node.");
        }
        if (spec.effectiveFrom() != null && spec.effectiveTo() != null
                && spec.effectiveTo().isBefore(spec.effectiveFrom())) {
            throw invalidPack("Service-pack effectiveTo cannot be earlier than effectiveFrom.");
        }

        // Validate unique source IDs
        Set<String> sourceIds = new LinkedHashSet<>();
        if (spec.sources() != null) {
            for (JourneySpecDefinition.SourceDefinition src : spec.sources()) {
                if (isBlank(src.sourceId())) {
                    throw invalidPack("SourceDefinition sourceId must not be blank.");
                }
                if (!sourceIds.add(src.sourceId())) {
                    throw invalidPack("Duplicate sourceId: " + src.sourceId());
                }
            }
        }

        // Validate unique fact keys
        Set<String> factKeys = new LinkedHashSet<>();
        for (JourneySpecDefinition.FactDefinition f : spec.facts()) {
            if (isBlank(f.factKey())) {
                throw invalidPack("FactDefinition factKey must not be blank.");
            }
            if (f.valueType() == null) {
                throw invalidPack("Fact '" + f.factKey() + "' must declare a valueType.");
            }
            if (!factKeys.add(f.factKey())) {
                throw invalidPack("Duplicate factKey: " + f.factKey());
            }
            if (!isBlank(f.sourceId()) && !sourceIds.contains(f.sourceId())) {
                throw invalidPack("Fact '" + f.factKey() + "' references unknown sourceId: " + f.sourceId());
            }
        }

        // Validate fact dependencies & applicableWhen
        for (JourneySpecDefinition.FactDefinition f : spec.facts()) {
            if (f.dependsOnFacts() != null) {
                for (String dep : f.dependsOnFacts()) {
                    if (!factKeys.contains(dep)) {
                        throw invalidPack("Fact '" + f.factKey() + "' depends on unknown factKey: " + dep);
                    }
                }
            }
            if (f.applicableWhen() != null) {
                for (String condKey : f.applicableWhen().keySet()) {
                    if (!factKeys.contains(condKey)) {
                        throw invalidPack("Fact '" + f.factKey() + "' applicableWhen references unknown factKey: " + condKey);
                    }
                }
            }
        }

        // Validate workflow nodes
        Set<String> nodeKeys = new LinkedHashSet<>();
        for (JourneySpecDefinition.WorkflowNodeDefinition n : spec.workflowNodes()) {
            if (isBlank(n.nodeKey())) {
                throw invalidPack("WorkflowNodeDefinition nodeKey must not be blank.");
            }
            if (!nodeKeys.add(n.nodeKey())) {
                throw invalidPack("Duplicate nodeKey: " + n.nodeKey());
            }
            if (n.dependsOnFacts() != null) {
                for (String dep : n.dependsOnFacts()) {
                    if (!factKeys.contains(dep)) {
                        throw invalidPack("Workflow node '" + n.nodeKey() + "' references unknown factKey: " + dep);
                    }
                }
            }
        }

        // Validate rules
        Set<String> ruleKeys = new LinkedHashSet<>();
        if (spec.rules() != null) {
            for (JourneySpecDefinition.RuleDefinition r : spec.rules()) {
                if (isBlank(r.ruleKey())) {
                    throw invalidPack("RuleDefinition ruleKey must not be blank.");
                }
                if (!ruleKeys.add(r.ruleKey())) {
                    throw invalidPack("Duplicate ruleKey: " + r.ruleKey());
                }
                if (r.whenFactsMatch() != null) {
                    for (String condKey : r.whenFactsMatch().keySet()) {
                        if (!factKeys.contains(condKey)) {
                            throw invalidPack("Rule '" + r.ruleKey() + "' references unknown factKey: " + condKey);
                        }
                    }
                }
                if (!isBlank(r.sourceId()) && !sourceIds.contains(r.sourceId())) {
                    throw invalidPack("Rule '" + r.ruleKey() + "' references unknown sourceId: " + r.sourceId());
                }
            }
        }

        // Validate documents
        Set<String> docKeys = new LinkedHashSet<>();
        if (spec.requiredDocuments() != null) {
            for (JourneySpecDefinition.DocumentRequirement d : spec.requiredDocuments()) {
                if (isBlank(d.documentKey())) {
                    throw invalidPack("DocumentRequirement documentKey must not be blank.");
                }
                if (!docKeys.add(d.documentKey())) {
                    throw invalidPack("Duplicate documentKey: " + d.documentKey());
                }
                if (d.appliesWhen() != null) {
                    for (String condKey : d.appliesWhen().keySet()) {
                        if (!factKeys.contains(condKey)) {
                            throw invalidPack("Document '" + d.documentKey() + "' appliesWhen references unknown factKey: " + condKey);
                        }
                    }
                }
                if (!isBlank(d.sourceId()) && !sourceIds.contains(d.sourceId())) {
                    throw invalidPack("Document '" + d.documentKey() + "' references unknown sourceId: " + d.sourceId());
                }
            }
        }
    }

    /**
     * Validates and persists a versioned service pack into PostgreSQL.
     */
    @Transactional
    public ServicePackEntity saveValidatedPack(
            String packKey,
            int version,
            String specJson,
            boolean publish,
            UUID previousVersionId
    ) {
        JourneySpecDefinition spec = parseAndValidate(specJson);
        String canonicalJson = serialize(spec);
        String checksum = sha256(canonicalJson);

        ServicePackEntity entity = new ServicePackEntity();
        entity.setPackKey(packKey != null && !packKey.isBlank() ? packKey : spec.journeyKey());
        entity.setVersion(version);
        entity.setName(spec.title());
        entity.setDescription(spec.fixtureNotice());
        entity.setServiceCategory(spec.journeyType());
        entity.setSynthetic(spec.syntheticFixture());
        entity.setApprovalStatus(spec.syntheticFixture() ? "SYNTHETIC_DEMO" : (publish ? "APPROVED" : "DRAFT"));
        entity.setSourceAuthority(spec.department());
        entity.setJurisdiction(spec.jurisdiction());
        entity.setDepartment(spec.department());
        entity.setAcademicYear(spec.academicYear());
        entity.setJourneyType(spec.journeyType() != null ? spec.journeyType() : "OTHER");
        entity.setPublicationStatus(publish ? "PUBLISHED" : "VALIDATED");
        entity.setEffectiveFrom(spec.effectiveFrom());
        entity.setEffectiveTo(spec.effectiveTo());
        entity.setLastVerifiedAt(spec.lastVerifiedAt());
        entity.setPreviousVersionId(previousVersionId);
        entity.setSpecJson(canonicalJson);
        entity.setChecksum(checksum);
        if (publish) {
            entity.setPublishedAt(Instant.now());
        }
        return packRepository.save(entity);
    }

    /**
     * Loads the exact bound service pack by its UUID (used for existing sessions so
     * publishing a newer pack version never silently mutates an active citizen journey).
     */
    public LoadedServicePack loadById(UUID packId, LocalDate asOf) {
        if (packId == null) {
            throw unavailable("Session is missing a bound servicePackId.");
        }
        ServicePackEntity entity = packRepository.findById(packId)
                .orElseThrow(() -> unavailable("Bound service pack not found: " + packId));
        return toLoadedPack(entity, asOf);
    }

    /**
     * Resolves an active, published, effective service pack from PostgreSQL.
     * NEVER silently falls back to SyntheticJourneyCatalog.
     */
    public LoadedServicePack resolveActivePack(String packKey, Integer requestedVersion, LocalDate asOf) {
        boolean allowSynthetic = properties != null && properties.packs() != null && properties.packs().allowSyntheticDev();
        LocalDate effectiveDate = asOf != null ? asOf : LocalDate.now();

        List<ServicePackEntity> candidates;
        if (packKey != null && !packKey.isBlank()) {
            if (requestedVersion != null) {
                Optional<ServicePackEntity> exact = packRepository.findByPackKeyAndVersion(packKey, requestedVersion);
                candidates = exact.map(List::of).orElse(List.of());
            } else {
                candidates = packRepository.findPublishedByPackKey(packKey);
            }
        } else {
            candidates = packRepository.findByPublicationStatus("PUBLISHED");
        }

        for (ServicePackEntity entity : candidates) {
            if (isBlank(entity.getSpecJson())) {
                continue;
            }
            if (entity.isSynthetic() && !allowSynthetic) {
                continue; // Strictly forbid synthetic packs when allowSyntheticDev=false (prod)
            }
            if (isNotYetEffective(entity, effectiveDate)) {
                continue;
            }
            if (isExpired(entity, effectiveDate)) {
                continue;
            }
            return toLoadedPack(entity, effectiveDate);
        }

        throw unavailable("No published, effective service pack available"
                + (packKey != null ? " for packKey='" + packKey + "'" : "")
                + (allowSynthetic ? "." : " (synthetic packs are disabled in this environment)."));
    }

    /**
     * Rolls back a published pack to its linked previous_version_id safely
     * by archiving the current version and re-publishing the previous version.
     */
    @Transactional
    public ServicePackEntity rollback(UUID currentPackId) {
        ServicePackEntity current = packRepository.findById(currentPackId)
                .orElseThrow(() -> unavailable("Pack not found for rollback: " + currentPackId));
        if (current.getPreviousVersionId() == null) {
            throw invalidPack("Pack '" + current.getPackKey() + "' v" + current.getVersion()
                    + " has no previousVersionId to roll back to.");
        }
        ServicePackEntity previous = packRepository.findById(current.getPreviousVersionId())
                .orElseThrow(() -> unavailable("Previous pack version not found: " + current.getPreviousVersionId()));
        parseAndValidate(previous.getSpecJson());

        current.setPublicationStatus("ARCHIVED");
        packRepository.save(current);

        previous.setPublicationStatus("PUBLISHED");
        previous.setPublishedAt(Instant.now());
        return packRepository.save(previous);
    }

    public VersionComparison compareVersions(UUID fromPackId, UUID toPackId) {
        LoadedServicePack from = loadById(fromPackId, LocalDate.now());
        LoadedServicePack to = loadById(toPackId, LocalDate.now());

        Set<String> fromFacts = keysOf(from.spec().facts(), JourneySpecDefinition.FactDefinition::factKey);
        Set<String> toFacts = keysOf(to.spec().facts(), JourneySpecDefinition.FactDefinition::factKey);
        Set<String> fromRules = keysOf(from.spec().rules(), JourneySpecDefinition.RuleDefinition::ruleKey);
        Set<String> toRules = keysOf(to.spec().rules(), JourneySpecDefinition.RuleDefinition::ruleKey);
        Set<String> fromDocs = keysOf(from.spec().requiredDocuments(), JourneySpecDefinition.DocumentRequirement::documentKey);
        Set<String> toDocs = keysOf(to.spec().requiredDocuments(), JourneySpecDefinition.DocumentRequirement::documentKey);

        return new VersionComparison(
                to.entity().getPackKey(),
                from.entity().getVersion(),
                to.entity().getVersion(),
                diff(toFacts, fromFacts),
                diff(fromFacts, toFacts),
                diff(toRules, fromRules),
                diff(fromRules, toRules),
                diff(toDocs, fromDocs),
                diff(fromDocs, toDocs)
        );
    }

    public boolean isExpired(ServicePackEntity entity, LocalDate asOf) {
        return entity.getEffectiveTo() != null && asOf != null && asOf.isAfter(entity.getEffectiveTo());
    }

    public boolean isNotYetEffective(ServicePackEntity entity, LocalDate asOf) {
        return entity.getEffectiveFrom() != null && asOf != null && asOf.isBefore(entity.getEffectiveFrom());
    }

    public boolean isStale(ServicePackEntity entity, LocalDate asOf, int maxAgeDays) {
        if (entity.getLastVerifiedAt() == null || asOf == null) {
            return false;
        }
        return entity.getLastVerifiedAt().plusDays(maxAgeDays).isBefore(asOf);
    }

    private LoadedServicePack toLoadedPack(ServicePackEntity entity, LocalDate asOf) {
        String checksum = entity.getChecksum();
        JourneySpecDefinition spec;
        if (checksum == null || checksum.isBlank()) {
            spec = parseAndValidate(entity.getSpecJson());
        } else {
            String cacheKey = entity.getId() + ":" + checksum;
            spec = parsedSpecs.computeIfAbsent(cacheKey, ignored -> parseAndValidate(entity.getSpecJson()));
        }
        LocalDate effectiveDate = asOf != null ? asOf : LocalDate.now();
        return new LoadedServicePack(
                entity,
                spec,
                isExpired(entity, effectiveDate) || spec.isExpired(effectiveDate),
                isStale(entity, effectiveDate, 180)
        );
    }

    public String serialize(JourneySpecDefinition spec) {
        try {
            return objectMapper.writeValueAsString(spec);
        } catch (Exception e) {
            throw invalidPack("Failed to serialize service pack: " + e.getMessage());
        }
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private <T> Set<String> keysOf(List<T> list, java.util.function.Function<T, String> fn) {
        Set<String> set = new LinkedHashSet<>();
        if (list != null) {
            for (T item : list) {
                set.add(fn.apply(item));
            }
        }
        return set;
    }

    private List<String> diff(Set<String> a, Set<String> b) {
        return a.stream().filter(x -> !b.contains(x)).toList();
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private ApiException invalidPack(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SERVICE_PACK", message);
    }

    private ApiException unavailable(String message) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_PACK_UNAVAILABLE", message);
    }
}
