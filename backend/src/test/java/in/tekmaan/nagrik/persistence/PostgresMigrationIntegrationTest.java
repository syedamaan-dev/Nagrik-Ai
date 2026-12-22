package in.tekmaan.nagrik.persistence;

import in.tekmaan.nagrik.config.DatabaseMigrationRunner;
import in.tekmaan.nagrik.knowledge.KnowledgeService;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.entity.SessionEntity;
import in.tekmaan.nagrik.persistence.entity.ConversationMessageEntity;
import in.tekmaan.nagrik.persistence.repository.ConversationMessageRepository;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import in.tekmaan.nagrik.persistence.repository.SessionRepository;
import in.tekmaan.nagrik.persistence.repository.SourceChunkRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("test")
class PostgresMigrationIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("nagrik.migrations.enabled", () -> true);
    }

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DatabaseMigrationRunner migrationRunner;

    @Autowired
    private ServicePackRepository packRepository;

    @Autowired
    private SourceChunkRepository sourceChunkRepository;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private ConversationMessageRepository messageRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void appliesPostgresSchemaOnceAndVerifiesMigrationChecksums() {
        Long migratedCount = jdbc.sql("SELECT COUNT(*) FROM schema_migrations")
                .query(Long.class)
                .single();
        assertEquals(DatabaseMigrationRunner.MIGRATIONS.size(), migratedCount);

        migrationRunner.runMigrations();

        Long repeatedCount = jdbc.sql("SELECT COUNT(*) FROM schema_migrations")
                .query(Long.class)
                .single();
        assertEquals(migratedCount, repeatedCount);
        assertEquals(13, jdbc.sql("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('service_packs', 'source_documents', 'source_chunks',
                    'sessions', 'conversation_messages', 'citizen_facts', 'fact_events',
                    'workflow_nodes', 'impact_evaluations', 'clarification_events',
                    'service_readiness_cases', 'audit_events', 'schema_migrations')
                """).query(Long.class).single());
        assertEquals(2, jdbc.sql("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'conversation_messages'
                  AND column_name IN ('original_content', 'translation_status')
                """).query(Long.class).single());
    }

    @Test
    void mapsNativeUuidAndTimestamptzAndRollsBackTransactions() {
        Instant timestamp = Instant.parse("2026-10-03T08:14:15.123456Z");
        ServicePackEntity pack = new ServicePackEntity();
        pack.setPackKey("postgres-test-" + UUID.randomUUID());
        pack.setName("PostgreSQL mapping test");
        pack.setCreatedAt(timestamp);
        pack.setUpdatedAt(timestamp);
        ServicePackEntity savedPack = packRepository.save(pack);
        ServicePackEntity loadedPack = packRepository.findById(savedPack.getId()).orElseThrow();

        assertEquals(savedPack.getId(), loadedPack.getId());
        assertEquals(timestamp, loadedPack.getCreatedAt());

        SessionEntity session = new SessionEntity();
        session.setSessionToken("postgres-test-" + UUID.randomUUID());
        session.setServicePackId(savedPack.getId());
        session.setPreferredLanguage("en-IN");
        session.setChannel("WEB_TEXT");
        session.setStatus("ACTIVE");
        SessionEntity savedSession = sessionRepository.save(session);
        SessionEntity loadedSession = sessionRepository.findById(savedSession.getId()).orElseThrow();
        assertEquals(savedSession.getId(), loadedSession.getId());
        assertTrue(Duration.between(savedSession.getCreatedAt(), loadedSession.getCreatedAt()).abs()
                .compareTo(Duration.ofMillis(1)) < 0);

        ConversationMessageEntity message = new ConversationMessageEntity();
        message.setSessionId(savedSession.getId());
        message.setSender("ASSISTANT");
        message.setContent("नमस्ते");
        message.setOriginalContent("Hello");
        message.setTranslationStatus("TRANSLATED");
        message.setLanguageCode("hi-IN");
        ConversationMessageEntity savedMessage = messageRepository.save(message);
        ConversationMessageEntity loadedMessage = messageRepository.findById(savedMessage.getId()).orElseThrow();
        assertEquals("नमस्ते", loadedMessage.getContent());
        assertEquals("Hello", loadedMessage.getOriginalContent());
        assertEquals("TRANSLATED", loadedMessage.getTranslationStatus());

        String rollbackKey = "postgres-rollback-" + UUID.randomUUID();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            ServicePackEntity rolledBack = new ServicePackEntity();
            rolledBack.setPackKey(rollbackKey);
            rolledBack.setName("Rolled back");
            packRepository.save(rolledBack);
            throw new IllegalStateException("Rollback test");
        }));
        assertTrue(packRepository.findByPackKeyAndVersion(rollbackKey, 1).isEmpty());

        sessionRepository.deleteById(savedSession.getId());
        packRepository.deleteById(savedPack.getId());
    }

    @Test
    void seedsPublishedEpassPackAndCitationsInPostgres() {
        ServicePackEntity pack = packRepository.findByPackKeyAndVersion(
                KnowledgeService.EPASS_PACK_KEY, 1).orElseThrow();

        assertEquals("APPROVED", pack.getApprovalStatus());
        assertEquals("PUBLISHED", pack.getPublicationStatus());
        assertFalse(sourceChunkRepository.findByServicePackId(pack.getId()).isEmpty());
    }
}
