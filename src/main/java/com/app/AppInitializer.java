package com.app;

import com.app.web.PasswordUtil;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Enumeration;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

/**
 * Creates the tables on startup if they are missing and seeds a first
 * administrator (admin / admin123) when there are no users at all.
 */
@WebListener
public class AppInitializer implements ServletContextListener {

    private static final String EMPLOYEES_TABLE =
            "CREATE TABLE IF NOT EXISTS employees ("
            + " id INT AUTO_INCREMENT PRIMARY KEY,"
            + " name VARCHAR(100) NOT NULL,"
            + " email VARCHAR(150) NOT NULL,"
            + " contact VARCHAR(20) NOT NULL,"
            + " age INT NOT NULL,"
            + " role VARCHAR(100) NOT NULL)";

    private static final String USERS_TABLE =
            "CREATE TABLE IF NOT EXISTS users ("
            + " id INT AUTO_INCREMENT PRIMARY KEY,"
            + " username VARCHAR(50) NOT NULL UNIQUE,"
            + " password_hash VARCHAR(255) NOT NULL,"
            + " role VARCHAR(20) NOT NULL,"
            + " employee_id INT NULL UNIQUE,"
            + " active BOOLEAN NOT NULL DEFAULT TRUE,"
            + " created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
            + " last_login TIMESTAMP NULL,"
            + " CONSTRAINT fk_users_employee FOREIGN KEY (employee_id)"
            + "   REFERENCES employees(id) ON DELETE SET NULL)";

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try (Connection c = DBConnection.getConnection(); Statement st = c.createStatement()) {
            st.execute(EMPLOYEES_TABLE);
            st.execute(USERS_TABLE);
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
                rs.next();
                if (rs.getInt(1) == 0) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO users (username, password_hash, role) VALUES (?, ?, 'ADMIN')")) {
                        ps.setString(1, "admin");
                        ps.setString(2, PasswordUtil.hash("admin123"));
                        ps.executeUpdate();
                    }
                    sce.getServletContext().log("EmployeeApp: created default admin user (admin / admin123). Change this password.");
                }
            }
        } catch (SQLException e) {
            sce.getServletContext().log("EmployeeApp: database setup failed: " + e.getMessage(), e);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // Avoid Tomcat memory-leak warnings on redeploy.
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver d = drivers.nextElement();
            if (d.getClass().getClassLoader() == cl) {
                try {
                    DriverManager.deregisterDriver(d);
                } catch (SQLException ignored) {
                    // shutting down
                }
            }
        }
        com.mysql.cj.jdbc.AbandonedConnectionCleanupThread.checkedShutdown();
    }
}
