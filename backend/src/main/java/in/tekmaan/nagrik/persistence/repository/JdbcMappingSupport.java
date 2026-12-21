package in.tekmaan.nagrik.persistence.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/**
 * Shared UUID and UTC timestamp conversion helpers for Spring JdbcClient repositories.
 */
final class JdbcMappingSupport {

    private JdbcMappingSupport() {}

    static String toStr(UUID uuid) {
        return uuid != null ? uuid.toString() : null;
    }

    static UUID getUuid(ResultSet rs, String column) throws SQLException {
        String val = rs.getString(column);
        return (val != null && !val.isBlank()) ? UUID.fromString(val) : null;
    }

    static Timestamp toTimestamp(Instant instant) {
        return instant != null ? Timestamp.from(instant) : null;
    }

    static Instant getInstant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts != null ? ts.toInstant() : null;
    }
}
