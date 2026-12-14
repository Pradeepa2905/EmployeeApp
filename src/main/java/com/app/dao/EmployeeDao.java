package com.app.dao;

import com.app.DBConnection;
import com.app.model.Employee;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EmployeeDao {

    private static final String SELECT =
            "SELECT e.id, e.name, e.email, e.contact, e.age, e.role, u.username "
            + "FROM employees e LEFT JOIN users u ON u.employee_id = e.id ";
    private static final String SEARCH =
            "WHERE e.name LIKE ? OR e.email LIKE ? OR e.contact LIKE ? OR e.role LIKE ? ";

    private EmployeeDao() {
    }

    public static List<Employee> search(String query, int offset, int limit) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + SEARCH + "ORDER BY e.id DESC LIMIT ? OFFSET ?")) {
            bindSearch(ps, query);
            ps.setInt(5, limit);
            ps.setInt(6, offset);
            return readAll(ps);
        }
    }

    public static int count(String query) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM employees e " + SEARCH)) {
            bindSearch(ps, query);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public static List<Employee> recent(int limit) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + "ORDER BY e.id DESC LIMIT ?")) {
            ps.setInt(1, limit);
            return readAll(ps);
        }
    }

    /** Employees with no login yet, plus the one currently linked to {@code includeId}. */
    public static List<Employee> withoutLogin(Integer includeId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     SELECT + "WHERE u.id IS NULL OR e.id = ? ORDER BY e.name")) {
            ps.setInt(1, includeId == null ? -1 : includeId);
            return readAll(ps);
        }
    }

    public static Employee find(int id) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + "WHERE e.id = ?")) {
            ps.setInt(1, id);
            List<Employee> list = readAll(ps);
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public static boolean emailTaken(String email, int excludeId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM employees WHERE LOWER(email) = LOWER(?) AND id <> ?")) {
            ps.setString(1, email);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static int insert(Employee e) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO employees (name, email, contact, age, role) VALUES (?, ?, ?, ?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, e.name);
            ps.setString(2, e.email);
            ps.setString(3, e.contact);
            ps.setInt(4, e.age);
            ps.setString(5, e.designation);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public static void update(Employee e) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE employees SET name = ?, email = ?, contact = ?, age = ?, role = ? WHERE id = ?")) {
            ps.setString(1, e.name);
            ps.setString(2, e.email);
            ps.setString(3, e.contact);
            ps.setInt(4, e.age);
            ps.setString(5, e.designation);
            ps.setInt(6, e.id);
            ps.executeUpdate();
        }
    }

    public static void updateContactDetails(int id, String email, String contact) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE employees SET email = ?, contact = ? WHERE id = ?")) {
            ps.setString(1, email);
            ps.setString(2, contact);
            ps.setInt(3, id);
            ps.executeUpdate();
        }
    }

    public static boolean delete(int id) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM employees WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** Designation -> head count, largest first. */
    public static Map<String, Integer> countByDesignation(int limit) throws SQLException {
        Map<String, Integer> result = new LinkedHashMap<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT role, COUNT(*) n FROM employees GROUP BY role ORDER BY n DESC, role LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), rs.getInt(2));
                }
            }
        }
        return result;
    }

    public static int averageAge() throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COALESCE(ROUND(AVG(age)), 0) FROM employees");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static void bindSearch(PreparedStatement ps, String query) throws SQLException {
        String like = "%" + escapeLike(query == null ? "" : query) + "%";
        for (int i = 1; i <= 4; i++) {
            ps.setString(i, like);
        }
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static List<Employee> readAll(PreparedStatement ps) throws SQLException {
        List<Employee> list = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Employee e = new Employee();
                e.id = rs.getInt("id");
                e.name = rs.getString("name");
                e.email = rs.getString("email");
                e.contact = rs.getString("contact");
                e.age = rs.getInt("age");
                e.designation = rs.getString("role");
                e.username = rs.getString("username");
                list.add(e);
            }
        }
        return list;
    }
}
