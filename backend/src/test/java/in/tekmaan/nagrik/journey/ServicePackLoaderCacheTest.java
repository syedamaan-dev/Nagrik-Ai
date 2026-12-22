package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.config.NagrikProperties;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ServicePackLoaderCacheTest {

    @Test
    void parsesPersistedPackOnceAcrossRepeatedSessionLoads() throws Exception {
        ObjectMapper objectMapper = spy(new ObjectMapper());
        ServicePackRepository repository = mock(ServicePackRepository.class);
        ServicePackEntity entity = new ServicePackEntity();
        UUID id = UUID.randomUUID();
        JourneySpecDefinition demoSpec = new SyntheticJourneyCatalog().getDemoSpec();
        entity.setId(id);
        entity.setChecksum("stable-checksum");
        entity.setSpecJson(objectMapper.writeValueAsString(demoSpec));
        when(repository.findById(id)).thenReturn(Optional.of(entity));

        ServicePackLoaderService loader =
                new ServicePackLoaderService(repository, objectMapper, new NagrikProperties(null, null, null, null));

        loader.loadById(id, LocalDate.of(2026, 10, 1));
        loader.loadById(id, LocalDate.of(2026, 10, 2));

        verify(objectMapper, times(1)).readValue(entity.getSpecJson(), JourneySpecDefinition.class);
        assertEquals(demoSpec.facts().size(), loader.loadById(id, LocalDate.of(2026, 10, 3)).spec().facts().size());
    }
}
