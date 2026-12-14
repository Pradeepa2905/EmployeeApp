package com.app.dao;

import com.app.DBConnection;
import com.app.model.Role;
import com.app.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public final class UserDao {

    private static final String SELECT =
            "SELECT u.id, u.username, u.password_hash, u.role, u.employee_id, u.active, u.last_login, "
            + "e.name AS employee_name FROM users u LEFT JOIN employees e ON e.id = u.employee_id ";

    private UserDao() {
    }

    public static User findById(int id) throws SQLException {
        return findOne("WHERE u.id = ?", String.valueOf(id));
    }

    public static User findByUsername(String username) throws SQLException {
        return findOne("WHERE u.username = ?", username);
    }

    public static List<User> listAll() throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + "ORDER BY u.role, u.username")) {
            return readAll(ps);
        }
    }

    public static boolean usernameTaken(String username, int excludeId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM users WHERE LOWER(username) = LOWER(?) AND id <> ?")) {
            ps.setString(1, username);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static int count(boolean activeOnly) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users" + (activeOnly ? " WHERE active = TRUE" : "");
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public static void insert(User u) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO users (username, password_hash, role, employee_id, active) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, u.username);
            ps.setString(2, u.passwordHash);
            ps.setString(3, u.role.name());
            setNullableInt(ps, 4, u.employeeId);
            ps.setBoolean(5, u.active);
            ps.executeUpdate();
        }
    }

    /** Updates everything except the password. */
    public static void update(User u) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE users SET username = ?, role = ?, employee_id = ?, active = ? WHERE id = ?")) {
            ps.setString(1, u.username);
            ps.setString(2, u.role.name());
            setNullableInt(ps, 3, u.employeeId);
            ps.setBoolean(4, u.active);
            ps.setInt(5, u.id);
            ps.executeUpdate();
        }
    }

    public static void updatePassword(int id, String passwordHash) throws SQLException {
        execute("UPDATE users SET password_hash = ? WHERE id = ?", passwordHash, id);
    }

    public static void touchLastLogin(int id) throws SQLException {
        execute("UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    public static boolean delete(int id) throws SQLException {
        return execute("DELETE FROM users WHERE id = ?", id) > 0;
    }

    private static int execute(String sql, Object... params) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            return ps.executeUpdate();
        }
    }

    private static User findOne(String where, String param) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + where)) {
            ps.setString(1, param);
            List<User> list = readAll(ps);
            return list.isEmpty() ? null : list.get(0);
        }
    }

    private static void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private static List<User> readAll(PreparedStatement ps) throws SQLException {
        List<User> list = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                User u = new User();
                u.id = rs.getInt("id");
                u.username = rs.getString("username");
                u.passwordHash = rs.getString("password_hash");
                u.role = Role.parse(rs.getString("role"));
                int empId = rs.getInt("employee_id");
                u.employeeId = rs.wasNull() ? null : empId;
                u.employeeName = rs.getString("employee_name");
                u.active = rs.getBoolean("active");
                u.lastLogin = rs.getTimestamp("last_login");
                list.add(u);
            }
        }
        return list;
    }
}
