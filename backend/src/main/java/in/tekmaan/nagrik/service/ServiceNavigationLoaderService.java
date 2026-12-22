package in.tekmaan.nagrik.service;

import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class ServiceNavigationLoaderService {

    private final ServicePackRepository packRepository;
    private final ObjectMapper objectMapper;

    public ServiceNavigationLoaderService(
            ServicePackRepository packRepository,
            ObjectMapper objectMapper
    ) {
        this.packRepository = packRepository;
        this.objectMapper = objectMapper;
    }

    public ServiceNavigationDefinition parseAndValidate(String json) {
        if (json == null || json.isBlank()) {
            throw invalid("Service-navigation pack JSON must not be empty.");
        }
        ServiceNavigationDefinition definition;
        try {
            definition = objectMapper.readValue(json, ServiceNavigationDefinition.class);
        } catch (Exception ex) {
            throw invalid("Malformed service-navigation JSON: " + ex.getMessage());
        }
        validate(definition);
        return definition;
    }

    public void validate(ServiceNavigationDefinition definition) {
        if (definition == null
                || isBlank(definition.serviceId())
                || isBlank(definition.version())
                || isBlank(definition.title())
                || isBlank(definition.sourceManifestPath())) {
            throw invalid("Service-navigation pack requires serviceId, version, title and sourceManifestPath.");
        }
        if (definition.sources() == null || definition.sources().isEmpty()) {
            throw invalid("Service-navigation pack requires at least one source.");
        }
        Set<String> sourceIds = new LinkedHashSet<>();
        for (ServiceNavigationDefinition.SourceDefinition source : definition.sources()) {
            if (isBlank(source.sourceId()) || !sourceIds.add(source.sourceId())) {
                throw invalid("Service-navigation source IDs must be present and unique.");
            }
            if (isBlank(source.url()) || isBlank(source.verifiedAt())) {
                throw invalid("Service-navigation source requires URL and verifiedAt.");
            }
        }
        validateDocumentSources(definition.mandatoryDocuments(), sourceIds, "mandatory");
        validateDocumentSources(definition.conditionalDocuments(), sourceIds, "conditional");
        if (definition.fee() != null && !sourceIds.contains(definition.fee().sourceId())) {
            throw invalid("Fee sourceId does not reference a declared source.");
        }
        if (definition.timeline() != null && !sourceIds.contains(definition.timeline().sourceId())) {
            throw invalid("Timeline sourceId does not reference a declared source.");
        }
    }

    public ServicePackEntity saveValidatedPack(
            String packKey,
            int version,
            String json
    ) {
        ServiceNavigationDefinition definition = parseAndValidate(json);
        String canonicalJson = serialize(definition);
        ServicePackEntity entity = new ServicePackEntity();
        entity.setPackKey(packKey != null && !packKey.isBlank() ? packKey : definition.serviceId());
        entity.setVersion(version);
        entity.setName(definition.title());
        entity.setDescription(definition.purpose());
        entity.setServiceCategory(definition.serviceCategory());
        entity.setSynthetic(false);
        entity.setApprovalStatus("APPROVED");
        entity.setSourceAuthority(definition.department());
        entity.setJurisdiction(definition.jurisdiction());
        entity.setDepartment(definition.department());
        entity.setJourneyType(definition.serviceCategory());
        entity.setPublicationStatus("PUBLISHED");
        entity.setEffectiveFrom(definition.effectiveFrom());
        entity.setEffectiveTo(definition.effectiveTo());
        entity.setLastVerifiedAt(definition.lastVerifiedAt());
        entity.setSpecJson(canonicalJson);
        entity.setChecksum(sha256(canonicalJson));
        entity.setPublishedAt(Instant.now());
        return packRepository.save(entity);
    }

    public String serialize(ServiceNavigationDefinition definition) {
        try {
            return objectMapper.writeValueAsString(definition);
        } catch (Exception ex) {
            throw invalid("Unable to serialize service-navigation definition.");
        }
    }

    private void validateDocumentSources(
            java.util.List<ServiceNavigationDefinition.DocumentRequirement> documents,
            Set<String> sourceIds,
            String category
    ) {
        if (documents == null) {
            return;
        }
        for (ServiceNavigationDefinition.DocumentRequirement document : documents) {
            if (isBlank(document.documentKey())
                    || isBlank(document.title())
                    || isBlank(document.sourceId())
                    || !sourceIds.contains(document.sourceId())) {
                throw invalid(category + " document requires a valid sourceId.");
            }
        }
    }

    private ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SERVICE_PACK", message);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw invalid("Unable to checksum service-navigation pack.");
        }
    }
}
