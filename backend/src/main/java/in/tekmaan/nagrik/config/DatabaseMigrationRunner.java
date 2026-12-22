package in.tekmaan.nagrik.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Objects;

/**
 * Lightweight, database-backed, version-tracked SQL migration runner.
 * Tracks migration checksums and applies every pending schema change in one
 * transaction. PostgreSQL advisory locking serializes concurrent application starts.
 */
@Component
@Order(1)
public class DatabaseMigrationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationRunner.class);

    public record Migration(String version, String scriptPath) {}

    public static final List<Migration> MIGRATIONS = List.of(
            new Migration("V1", "db/migration/V1__init_postgresql_schema.sql"),
            new Migration("V2", "db/migration/V2__service_pack_versioning.sql"),
            new Migration("V3", "db/migration/V3__widen_pathway_columns.sql"),
            new Migration("V4", "db/migration/V4__multilingual_conversation_content.sql")
    );

    private final DataSource dataSource;
    private final JdbcClient jdbcClient;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final boolean enabled;

    public DatabaseMigrationRunner(
            DataSource dataSource,
            JdbcClient jdbcClient,
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager,
            @Value("${nagrik.migrations.enabled:true}") boolean enabled
    ) {
        this.dataSource = dataSource;
        this.jdbcClient = jdbcClient;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.enabled = enabled;
    }

    @PostConstruct
    public void runMigrations() {
        if (!enabled) {
            log.info("DatabaseMigrationRunner disabled via nagrik.migrations.enabled=false");
            return;
        }
        transactionTemplate.executeWithoutResult(status -> {
            acquirePostgresLock();
            ensureTrackingTable();
            for (Migration migration : MIGRATIONS) {
                applyMigration(migration);
            }
        });
    }

    private void acquirePostgresLock() {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            if (isPostgres(connection)) {
                try (PreparedStatement statement =
                             connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                    statement.setLong(1, 557075330242L);
                    statement.execute();
                }
            }
            return null;
        });
    }

    private boolean isPostgres(Connection connection) throws java.sql.SQLException {
        return "PostgreSQL".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName());
    }

    private void applyMigration(Migration migration) {
        ClassPathResource resource = new ClassPathResource(migration.scriptPath());
        String checksum = computeChecksum(resource);
        String appliedChecksum = jdbcClient.sql("SELECT checksum FROM schema_migrations WHERE version = ?")
                .param(migration.version())
                .query(String.class)
                .optional()
                .orElse(null);
        if (appliedChecksum != null) {
            if (!Objects.equals(checksum, appliedChecksum)) {
                throw new IllegalStateException("Checksum mismatch for applied migration "
                        + migration.version() + " (" + migration.scriptPath() + ")");
            }
            log.debug("Migration {} already applied; checksum verified.", migration.version());
            return;
        }

        log.info("Applying database migration {} ({})", migration.version(), migration.scriptPath());
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(resource);
        populator.setContinueOnError(false);
        populator.execute(dataSource);

        jdbcClient.sql("""
                INSERT INTO schema_migrations (version, script_name, checksum, applied_at)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                """)
                .params(migration.version(), migration.scriptPath(), checksum)
                .update();
        log.info("Applied migration {} successfully (checksum={})",
                migration.version(), checksum.substring(0, 12));
    }

    private void ensureTrackingTable() {
        jdbcClient.sql("""
                CREATE TABLE IF NOT EXISTS schema_migrations (
                    version VARCHAR(32) NOT NULL,
                    script_name VARCHAR(255) NOT NULL,
                    checksum VARCHAR(64) NOT NULL,
                    applied_at TIMESTAMP WITH TIME ZONE NOT NULL,
                    PRIMARY KEY (version)
                )
                """).update();
    }

    private String computeChecksum(ClassPathResource resource) {
        try {
            byte[] bytes = resource.getContentAsByteArray();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Failed to checksum migration " + resource.getPath(), e);
        }
    }
}
