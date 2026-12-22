package in.tekmaan.nagrik.discovery;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class SourceManifestService {

    private final ObjectMapper objectMapper;

    public SourceManifestService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public SourceManifest load(String manifestPath) {
        if (manifestPath == null || manifestPath.isBlank()) {
            return null;
        }
        ClassPathResource resource = new ClassPathResource(manifestPath);
        if (!resource.exists()) {
            return null;
        }
        try {
            return objectMapper.readValue(resource.getInputStream(), SourceManifest.class);
        } catch (Exception ex) {
            return null;
        }
    }
}
