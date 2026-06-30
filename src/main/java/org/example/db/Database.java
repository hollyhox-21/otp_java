package org.example.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.example.config.AppConfig;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Owns the JDBC {@link DataSource} (HikariCP pool) for the application.
 * All DAOs obtain connections through here.
 */
public final class Database implements AutoCloseable {

    private final HikariDataSource dataSource;

    public Database(AppConfig config) {
        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(config.get("db.url"));
        hikari.setUsername(config.get("db.username"));
        hikari.setPassword(config.get("db.password"));
        hikari.setMaximumPoolSize(config.getInt("db.pool.maxSize", 10));
        hikari.setPoolName("otp-pool");
        // Driver is on the classpath; HikariCP detects it from the URL.
        this.dataSource = new HikariDataSource(hikari);
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public DataSource dataSource() {
        return dataSource;
    }

    @Override
    public void close() {
        dataSource.close();
    }
}
