package com.app;


import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

@WebServlet("/employees")
public class EmployeeServlet extends HttpServlet {

    private boolean isLoggedIn(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute("admin") != null;
    }


    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if (!isLoggedIn(request)) {
            response.sendRedirect("index.html");
            return;
        }

        String search = request.getParameter("search");
        if (search == null) {
            search = "";
        }

        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();


        out.println("<!DOCTYPE html><html><head><meta charset='UTF-8'><title>Employees</title>");
        out.println("<style>");
        out.println("body{font-family:Arial;background:white;margin:0}");
        out.println(".container{max-width:1000px;margin:30px auto;padding:20px;background:white;border-radius:8px}");
        out.println(".top{display:flex;justify-content:space-between;align-items:center}");
        out.println("input{padding:8px;margin:4px}");
        out.println("button,.btn{padding:8px 14px;background:blue;color:white;border:none;border-radius:4px;text-decoration:none;font-size:13px}");
        out.println(".del{background:red}");
        out.println("table{width:100%;border-collapse:collapse;margin-top:15px}");
        out.println("th,td{border:1px solid gray;padding:8px;text-align:left}");
        out.println("th{background:lightgray}");
        out.println("</style></head><body><div class='container'>");

        out.println("<div class='top'><h2>Employee Management</h2>");
        out.println("<a class='btn' href='logout'>Logout</a></div>");

  
        out.println("<h3>Add Employee</h3>");
        out.println("<form action='employees' method='post'>");
        out.println("<input type='hidden' name='action' value='add'>");
        out.println("<input name='name' placeholder='Name' required>");
        out.println("<input type='email' name='email' placeholder='Email' required>");
        out.println("<input name='contact' placeholder='Contact Number' required>");
        out.println("<input type='number' name='age' placeholder='Age' required>");
        out.println("<input name='role' placeholder='Role' required>");
        out.println("<button type='submit'>Add</button>");
        out.println("</form>");

        out.println("<h3>Search</h3>");
        out.println("<form action='employees' method='get'>");
        out.println("<input name='search' placeholder='Name, email, contact, role...' value='" + search + "'>");
        out.println("<button type='submit'>Search</button> ");
        out.println("<a class='btn' href='employees'>Clear</a>");
        out.println("</form>");

        out.println("<table><tr>"
        		+ "<th>ID</th>"
        		+ "<th>Name</th>"
        		+ "<th>Email</th>"
        		+ "<th>Contact</th>"
        		+ "<th>Age</th>"
        		+ "<th>Role</th>"
        		+ "<th>Action</th></tr>");

        Connection con = DBConnection.getConnection();

        if (con == null) {
            out.println("<tr><td colspan='7'>Database connection failed. Check console.</td></tr>");
        } else {
            try {
                String sql = "SELECT * FROM employees WHERE name LIKE ? OR email LIKE ? "
                           + "OR contact LIKE ? OR role LIKE ? ORDER BY id DESC";
                PreparedStatement ps = con.prepareStatement(sql);

                String like = "%" + search + "%";
                ps.setString(1, like);
                ps.setString(2, like);
                ps.setString(3, like);
                ps.setString(4, like);

                ResultSet rs = ps.executeQuery();
                boolean found = false;

                while (rs.next()) {
                    found = true;
                    int id = rs.getInt("id");

                    out.println("<tr>");
                    out.println("<td>" + id + "</td>");
                    out.println("<td>" + rs.getString("name") + "</td>");
                    out.println("<td>" + rs.getString("email") + "</td>");
                    out.println("<td>" + rs.getString("contact") + "</td>");
                    out.println("<td>" + rs.getInt("age") + "</td>");
                    out.println("<td>" + rs.getString("role") + "</td>");

                    out.println("<td><form action='employees' method='post' onsubmit=\"return confirm('Are you sure you want to delete this employee?')\">");
                    out.println("<input type='hidden' name='action' value='delete'>");
                    out.println("<input type='hidden' name='id' value='" + id + "'>");
                    out.println("<button class='del' type='submit'>Delete</button>");
                    out.println("</form></td>");
                    out.println("</tr>");
                }

                if (!found) {
                    out.println("<tr><td colspan='7'>No data found</td></tr>");
                }

                rs.close();
                ps.close();

            } catch (Exception e) {
                out.println("<tr><td colspan='7'>Error: " + e.getMessage() + "</td></tr>");
            } finally {
                try {
                    con.close();
                } catch (Exception e) {
                    System.out.println("Close error: " + e.getMessage());
                }
            }
        }

        out.println("</table></div></body></html>");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if (!isLoggedIn(request)) {
            response.sendRedirect("index.html");
            return;
        }

        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");

        Connection con = DBConnection.getConnection();

        if (con != null) {
            try {
                if ("add".equals(action)) {
                    String sql = "INSERT INTO employees (name, email, contact, age, role) VALUES (?, ?, ?, ?, ?)";
                    PreparedStatement ps = con.prepareStatement(sql);
                    ps.setString(1, request.getParameter("name"));
                    ps.setString(2, request.getParameter("email"));
                    ps.setString(3, request.getParameter("contact"));
                    ps.setInt(4, Integer.parseInt(request.getParameter("age")));
                    ps.setString(5, request.getParameter("role"));
                    ps.executeUpdate();
                    ps.close();

                } else if ("delete".equals(action)) {
                    String sql = "DELETE FROM employees WHERE id = ?";
                    PreparedStatement ps = con.prepareStatement(sql);
                    ps.setInt(1, Integer.parseInt(request.getParameter("id")));
                    ps.executeUpdate();
                    ps.close();
                }

            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            } finally {
                try {
                    con.close();
                } catch (Exception e) {
                    System.out.println("Close error: " + e.getMessage());
                }
            }
        }

        response.sendRedirect("employees");
    }
}