package org.example.dao;

import org.example.db.Database;
import org.example.model.Role;
import org.example.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access for the {@code users} table. */
public class UserDao {

    private final Database database;

    public UserDao(Database database) {
        this.database = database;
    }

    public User insert(String login, String passwordHash, Role role) {
        String sql = "INSERT INTO users (login, password_hash, role) VALUES (?, ?, ?)";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, login);
            ps.setString(2, passwordHash);
            ps.setString(3, role.name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                long id = keys.getLong(1);
                return findById(id).orElseThrow();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert user", e);
        }
    }

    public Optional<User> findById(long id) {
        return queryOne("SELECT * FROM users WHERE id = ?", ps -> ps.setLong(1, id));
    }

    public Optional<User> findByLogin(String login) {
        return queryOne("SELECT * FROM users WHERE login = ?", ps -> ps.setString(1, login));
    }

    public boolean existsByLogin(String login) {
        return findByLogin(login).isPresent();
    }

    public boolean adminExists() {
        String sql = "SELECT 1 FROM users WHERE role = 'ADMIN' LIMIT 1";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check for existing admin", e);
        }
    }

    /** Returns all non-admin users (admins are intentionally excluded). */
    public List<User> findAllNonAdmins() {
        String sql = "SELECT * FROM users WHERE role <> 'ADMIN' ORDER BY id";
        List<User> result = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to list users", e);
        }
    }

    /** Deletes a user; attached OTP codes are removed by ON DELETE CASCADE. */
    public boolean deleteById(long id) {
        String sql = "DELETE FROM users WHERE id = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete user", e);
        }
    }

    // --- helpers ---

    private interface ParamSetter {
        void set(PreparedStatement ps) throws SQLException;
    }

    private Optional<User> queryOne(String sql, ParamSetter setter) {
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            setter.set(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to query user", e);
        }
    }

    private User map(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("login"),
                rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getTimestamp("created_at").toInstant()
        );
    }
}
