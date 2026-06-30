package org.example.dao;

import org.example.db.Database;
import org.example.model.OtpConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Data access for the singleton {@code otp_config} table (always id = 1). */
public class OtpConfigDao {

    private final Database database;

    public OtpConfigDao(Database database) {
        this.database = database;
    }

    public OtpConfig get() {
        String sql = "SELECT code_length, ttl_seconds FROM otp_config WHERE id = 1";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new IllegalStateException("otp_config row is missing");
            }
            return new OtpConfig(rs.getInt("code_length"), rs.getInt("ttl_seconds"));
        } catch (SQLException e) {
            throw new RuntimeException("Failed to read OTP config", e);
        }
    }

    /** Updates the single config row in place; never creates a second row. */
    public void update(int codeLength, int ttlSeconds) {
        String sql = "UPDATE otp_config SET code_length = ?, ttl_seconds = ? WHERE id = 1";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, codeLength);
            ps.setInt(2, ttlSeconds);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update OTP config", e);
        }
    }
}
