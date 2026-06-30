package org.example.dao;

import org.example.db.Database;
import org.example.model.OtpCode;
import org.example.model.OtpStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

/** Data access for the {@code otp_codes} table. */
public class OtpCodeDao {

    private final Database database;

    public OtpCodeDao(Database database) {
        this.database = database;
    }

    public OtpCode insert(long userId, String operationId, String code,
                          Instant createdAt, Instant expiresAt) {
        String sql = """
                INSERT INTO otp_codes (user_id, operation_id, code, status, created_at, expires_at)
                VALUES (?, ?, ?, 'ACTIVE', ?, ?)
                """;
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setString(2, operationId);
            ps.setString(3, code);
            ps.setTimestamp(4, Timestamp.from(createdAt));
            ps.setTimestamp(5, Timestamp.from(expiresAt));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return findById(keys.getLong(1)).orElseThrow();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert OTP code", e);
        }
    }

    public Optional<OtpCode> findById(long id) {
        String sql = "SELECT * FROM otp_codes WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find OTP code", e);
        }
    }

    /**
     * Finds an ACTIVE code for a user matching the given value. When operationId
     * is non-null it must match too; when null only the (user, code) pair is used.
     */
    public Optional<OtpCode> findActiveForValidation(long userId, String operationId, String code) {
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM otp_codes WHERE user_id = ? AND code = ? AND status = 'ACTIVE'");
        if (operationId != null) {
            sql.append(" AND operation_id = ?");
        }
        sql.append(" ORDER BY created_at DESC LIMIT 1");

        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, userId);
            ps.setString(2, code);
            if (operationId != null) {
                ps.setString(3, operationId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to query OTP code for validation", e);
        }
    }

    /** Marks a single code as USED, stamping used_at. Returns rows affected. */
    public int markUsed(long id, Instant usedAt) {
        String sql = "UPDATE otp_codes SET status = 'USED', used_at = ? WHERE id = ? AND status = 'ACTIVE'";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.from(usedAt));
            ps.setLong(2, id);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to mark OTP code as used", e);
        }
    }

    /**
     * Flips every ACTIVE code whose expiry has passed to EXPIRED.
     * Used by the background scheduler. Returns the number of codes updated.
     */
    public int expireOverdue(Instant now) {
        String sql = "UPDATE otp_codes SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND expires_at <= ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.from(now));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to expire overdue OTP codes", e);
        }
    }

    private OtpCode map(ResultSet rs) throws SQLException {
        OtpCode c = new OtpCode();
        c.setId(rs.getLong("id"));
        c.setUserId(rs.getLong("user_id"));
        c.setOperationId(rs.getString("operation_id"));
        c.setCode(rs.getString("code"));
        c.setStatus(OtpStatus.valueOf(rs.getString("status")));
        c.setCreatedAt(rs.getTimestamp("created_at").toInstant());
        c.setExpiresAt(rs.getTimestamp("expires_at").toInstant());
        Timestamp usedAt = rs.getTimestamp("used_at");
        c.setUsedAt(usedAt == null ? null : usedAt.toInstant());
        return c;
    }
}
