package in.tekmaan.nagrik.persistence;

import in.tekmaan.nagrik.config.DatabaseMigrationRunner;
import in.tekmaan.nagrik.persistence.entity.AuditEventEntity;
import in.tekmaan.nagrik.persistence.entity.FactEventEntity;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.entity.SessionEntity;
import in.tekmaan.nagrik.persistence.repository.AuditEventRepository;
import in.tekmaan.nagrik.persistence.repository.FactEventRepository;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import in.tekmaan.nagrik.persistence.repository.SessionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies Spring JdbcClient repository CRUD, UUID/timestamp mapping,
 * transaction rollback, and append-only enforcement on audit_events and fact_events.
 */
@SpringBootTest
@ActiveProfiles("test")
class JdbcPersistenceTest {

    @Autowired
    private ServicePackRepository packRepo;

    @Autowired
    private SessionRepository sessionRepo;

    @Autowired
    private AuditEventRepository auditRepo;

    @Autowired
    private FactEventRepository factEventRepo;

    @Autowired
    private PlatformTransactionManager txManager;

    @Autowired
    private DatabaseMigrationRunner migrationRunner;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void migrationsAreRepeatSafeAndRejectChecksumDrift() {
        Long initialCount = jdbc.sql("SELECT COUNT(*) FROM schema_migrations")
                .query(Long.class).single();
        migrationRunner.runMigrations();
        assertEquals(initialCount, jdbc.sql("SELECT COUNT(*) FROM schema_migrations")
                .query(Long.class).single());

        String originalChecksum = jdbc.sql("SELECT checksum FROM schema_migrations WHERE version = 'V1'")
                .query(String.class).single();
        jdbc.sql("UPDATE schema_migrations SET checksum = 'invalid' WHERE version = 'V1'").update();
        try {
            assertThrows(IllegalStateException.class, migrationRunner::runMigrations);
        } finally {
            jdbc.sql("UPDATE schema_migrations SET checksum = ? WHERE version = 'V1'")
                    .param(originalChecksum)
                    .update();
        }
    }

    @Test
    void auditAndFactEventsRejectModification() {
        SessionEntity session = new SessionEntity();
        session.setSessionToken("tok_" + UUID.randomUUID());
        session.setPreferredLanguage("en-IN");
        session.setChannel("WEB_TEXT");
        session.setStatus("ACTIVE");
        session = sessionRepo.save(session);

        AuditEventEntity audit = new AuditEventEntity();
        audit.setSessionId(session.getId());
        audit.setActorRole("SYSTEM");
        audit.setEventCategory("TEST");
        audit.setEventAction("CREATED");
        AuditEventEntity savedAudit = auditRepo.save(audit);
        assertNotNull(savedAudit.getId());

        assertThrows(UnsupportedOperationException.class, () -> auditRepo.save(savedAudit));

        FactEventEntity fe = new FactEventEntity();
        fe.setSessionId(session.getId());
        fe.setFactKey("service_type");
        fe.setEventType("CONFIRMED");
        fe.setNewState("CONFIRMED");
        fe.setNewValue("INCOME_CERTIFICATE");
        fe.setActor("CITIZEN");
        FactEventEntity savedFe = factEventRepo.save(fe);
        assertNotNull(savedFe.getId());

        assertThrows(UnsupportedOperationException.class, () -> factEventRepo.save(savedFe));

        // Cleanup test session
        sessionRepo.deleteById(session.getId());
    }

    @Test
    void transactionRollbackRevertsPersistedWrites() {
        String packKey = "rollback-test-" + UUID.randomUUID();
        TransactionTemplate tx = new TransactionTemplate(txManager);

        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            ServicePackEntity pack = new ServicePackEntity();
            pack.setPackKey(packKey);
            pack.setVersion(1);
            pack.setName("Rollback Test Pack");
            pack.setSynthetic(true);
            pack.setApprovalStatus("DRAFT");
            packRepo.save(pack);
            throw new IllegalStateException("Force rollback");
        }));

        assertTrue(packRepo.findByPackKeyAndVersion(packKey, 1).isEmpty());
    }

    @Test
    void supportsFullCrudAndUuidRoundTripOnServicePacks() {
        ServicePackEntity pack = new ServicePackEntity();
        pack.setPackKey("crud-test-" + UUID.randomUUID());
        pack.setVersion(1);
        pack.setName("Initial Name");
        pack.setSpecJson("{\"journeyKey\":\"crud-test\"}");
        pack.setSynthetic(true);
        pack.setApprovalStatus("DRAFT");
        pack = packRepo.save(pack);

        UUID id = pack.getId();
        assertNotNull(id);
        assertEquals("Initial Name", packRepo.findById(id).orElseThrow().getName());
        assertEquals("{\"journeyKey\":\"crud-test\"}", packRepo.findById(id).orElseThrow().getSpecJson());

        pack.setName("Updated Name");
        pack.setApprovalStatus("SYNTHETIC_DEMO");
        packRepo.save(pack);
        assertEquals("Updated Name", packRepo.findById(id).orElseThrow().getName());

        packRepo.deleteById(id);
        assertTrue(packRepo.findById(id).isEmpty());
    }
}
