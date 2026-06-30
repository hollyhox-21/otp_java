package org.example.db;

import org.example.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates the database schema (idempotently) on application startup and seeds
 * the single OTP configuration row.
 *
 * <p>Three tables, as required:
 * <ul>
 *     <li>{@code users} — login, hashed password, role</li>
 *     <li>{@code otp_config} — singleton (PK pinned to 1, never more than one row)</li>
 *     <li>{@code otp_codes} — codes with operation id and ACTIVE/EXPIRED/USED status</li>
 * </ul>
 */
public final class SchemaInitializer {

    private static final Logger log = LoggerFactory.getLogger(SchemaInitializer.class);

    private final Database database;
    private final AppConfig config;

    public SchemaInitializer(Database database, AppConfig config) {
        this.database = database;
        this.config = config;
    }

    public void initialize() {
        try (Connection conn = database.getConnection();
             Statement st = conn.createStatement()) {

            st.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id            BIGSERIAL PRIMARY KEY,
                        login         VARCHAR(100) NOT NULL UNIQUE,
                        password_hash VARCHAR(255) NOT NULL,
                        role          VARCHAR(20)  NOT NULL
                                      CHECK (role IN ('ADMIN', 'USER')),
                        created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
                    )
                    """);

            // Singleton config: id is pinned to 1 so a second insert is impossible.
            st.execute("""
                    CREATE TABLE IF NOT EXISTS otp_config (
                        id          INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
                        code_length INT NOT NULL CHECK (code_length BETWEEN 4 AND 10),
                        ttl_seconds INT NOT NULL CHECK (ttl_seconds > 0)
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS otp_codes (
                        id           BIGSERIAL PRIMARY KEY,
                        user_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        operation_id VARCHAR(255),
                        code         VARCHAR(10) NOT NULL,
                        status       VARCHAR(20) NOT NULL
                                     CHECK (status IN ('ACTIVE', 'EXPIRED', 'USED')),
                        created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
                        expires_at   TIMESTAMPTZ NOT NULL,
                        used_at      TIMESTAMPTZ
                    )
                    """);

            st.execute("CREATE INDEX IF NOT EXISTS idx_otp_codes_user ON otp_codes(user_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_otp_codes_status ON otp_codes(status)");

            seedConfig(conn);

            log.info("Database schema initialized");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to initialize database schema", e);
        }
    }

    /** Inserts the single config row on first start; leaves it untouched afterwards. */
    private void seedConfig(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            int codeLength = config.getInt("otp.default.codeLength", 6);
            int ttlSeconds = config.getInt("otp.default.ttlSeconds", 300);
            st.execute("""
                    INSERT INTO otp_config (id, code_length, ttl_seconds)
                    VALUES (1, %d, %d)
                    ON CONFLICT (id) DO NOTHING
                    """.formatted(codeLength, ttlSeconds));
        }
    }
}
