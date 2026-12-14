package com.app.servlet;

import com.app.dao.EmployeeDao;
import com.app.dao.UserDao;
import com.app.model.Employee;
import com.app.model.Role;
import com.app.model.User;
import com.app.web.Html;
import com.app.web.Web;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/dashboard")
public class DashboardServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        User me = Web.currentUser(req);
        String ctx = req.getContextPath();
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"page-head\"><div><h1>Welcome, ").append(Html.e(me.username)).append("</h1>")
          .append("<p class=\"muted\">Signed in as ").append(Html.e(me.role.label())).append("</p></div></div>");

        try {
            if (me.hasRole(Role.ADMIN, Role.HR)) {
                managerView(sb, ctx, me);
            } else {
                employeeView(sb, ctx, me);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        Html.render(req, resp, "Dashboard", "dashboard", sb);
    }

    private void managerView(StringBuilder sb, String ctx, User me) throws SQLException {
        int total = EmployeeDao.count("");
        Map<String, Integer> byDesignation = EmployeeDao.countByDesignation(1000);

        sb.append("<div class=\"stats\">");
        stat(sb, "Employees", String.valueOf(total));
        stat(sb, "Designations", String.valueOf(byDesignation.size()));
        stat(sb, "Average age", total == 0 ? "–" : String.valueOf(EmployeeDao.averageAge()));
        if (me.hasRole(Role.ADMIN)) {
            stat(sb, "Active logins", UserDao.count(true) + " / " + UserDao.count(false));
        }
        sb.append("</div><div class=\"grid-2\">");

        // Recent employees
        sb.append("<section class=\"card\"><div class=\"card-head\"><h2>Recently added</h2>")
          .append("<a class=\"btn btn-sm\" href=\"").append(ctx).append("/employees/new\">+ Add employee</a></div>");
        List<Employee> recent = EmployeeDao.recent(5);
        if (recent.isEmpty()) {
            sb.append("<p class=\"muted\">No employees yet.</p>");
        } else {
            sb.append("<ul class=\"list\">");
            for (Employee e : recent) {
                sb.append("<li><a href=\"").append(ctx).append("/employees/edit?id=").append(e.id).append("\">")
                  .append(Html.e(e.name)).append("</a><span class=\"muted\">").append(Html.e(e.designation))
                  .append("</span></li>");
            }
            sb.append("</ul>");
        }
        sb.append("</section>");

        // Head count by designation
        sb.append("<section class=\"card\"><div class=\"card-head\"><h2>By designation</h2></div>");
        if (byDesignation.isEmpty()) {
            sb.append("<p class=\"muted\">No data yet.</p>");
        } else {
            int max = byDesignation.values().iterator().next();
            sb.append("<ul class=\"bars\">");
            int shown = 0;
            for (Map.Entry<String, Integer> en : byDesignation.entrySet()) {
                if (shown++ == 6) {
                    break;
                }
                int pct = Math.max(4, en.getValue() * 100 / max);
                sb.append("<li><span class=\"bar-label\">").append(Html.e(en.getKey())).append("</span>")
                  .append("<span class=\"bar\"><span style=\"width:").append(pct).append("%\"></span></span>")
                  .append("<span class=\"bar-value\">").append(en.getValue()).append("</span></li>");
            }
            sb.append("</ul>");
        }
        sb.append("</section></div>");
    }

    private void employeeView(StringBuilder sb, String ctx, User me) throws SQLException {
        Employee e = me.employeeId == null ? null : EmployeeDao.find(me.employeeId);
        if (e == null) {
            sb.append("<div class=\"card empty\"><h2>No employee record linked</h2>")
              .append("<p class=\"muted\">Your login is not linked to an employee record yet. Ask an administrator to link it.</p></div>");
            return;
        }
        sb.append("<section class=\"card\"><div class=\"card-head\"><h2>My details</h2>")
          .append("<a class=\"btn btn-sm\" href=\"").append(ctx).append("/profile\">Edit profile</a></div>")
          .append(ProfileServlet.detailsList(e)).append("</section>");
    }

    private static void stat(StringBuilder sb, String label, String value) {
        sb.append("<div class=\"stat card\"><div class=\"stat-value\">").append(Html.e(value))
          .append("</div><div class=\"stat-label\">").append(Html.e(label)).append("</div></div>");
    }
}
