package in.tekmaan.nagrik.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/**
 * Lightweight, database-backed, version-tracked SQL migration runner.
 * Tracks applied migrations in `schema_migrations` so V1/V2 scripts execute
 * exactly ONCE per database and are safely skipped on subsequent restarts.
 */
@Component
@Order(1)
public class DatabaseMigrationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationRunner.class);

    public record Migration(String version, String scriptPath) {}

    public static final List<Migration> MIGRATIONS = List.of(
            new Migration("V1", "db/migration/V1__init_mysql_schema.sql"),
            new Migration("V2", "db/migration/V2__service_pack_versioning.sql"),
            new Migration("V3", "db/migration/V3__widen_pathway_columns.sql")
    );

    private final DataSource dataSource;
    private final JdbcClient jdbcClient;
    private final boolean enabled;

    public DatabaseMigrationRunner(
            DataSource dataSource,
            JdbcClient jdbcClient,
            @Value("${nagrik.migrations.enabled:true}") boolean enabled
    ) {
        this.dataSource = dataSource;
        this.jdbcClient = jdbcClient;
        this.enabled = enabled;
    }

    @PostConstruct
    public void runMigrations() {
        if (!enabled) {
            log.info("DatabaseMigrationRunner disabled via nagrik.migrations.enabled=false");
            return;
        }
        ensureTrackingTable();
        for (Migration m : MIGRATIONS) {
            Integer count = jdbcClient.sql("SELECT COUNT(*) FROM schema_migrations WHERE version = ?")
                    .param(m.version())
                    .query(Integer.class)
                    .single();
            if (count != null && count > 0) {
                log.debug("Migration {} already applied; skipping.", m.version());
                continue;
            }
            ClassPathResource resource = new ClassPathResource(m.scriptPath());
            String checksum = computeChecksum(resource);
            log.info("Applying database migration {} ({})", m.version(), m.scriptPath());
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator(resource);
            populator.setContinueOnError(false);
            populator.execute(dataSource);

            jdbcClient.sql("""
                    INSERT INTO schema_migrations (version, script_name, checksum, applied_at)
                    VALUES (?, ?, ?, ?)
                    """)
                    .params(m.version(), m.scriptPath(), checksum, Timestamp.from(Instant.now()))
                    .update();
            log.info("Applied migration {} successfully (checksum={})", m.version(), checksum.substring(0, 12));
        }
    }

    private void ensureTrackingTable() {
        jdbcClient.sql("""
                CREATE TABLE IF NOT EXISTS schema_migrations (
                    version VARCHAR(32) NOT NULL,
                    script_name VARCHAR(255) NOT NULL,
                    checksum VARCHAR(64) NOT NULL,
                    applied_at DATETIME(6) NOT NULL,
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
        } catch (Exception e) {
            throw new IllegalStateException("Failed to checksum migration " + resource.getPath(), e);
        }
    }
}
