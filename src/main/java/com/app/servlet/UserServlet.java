package com.app.servlet;

import com.app.dao.EmployeeDao;
import com.app.dao.UserDao;
import com.app.model.Employee;
import com.app.model.Role;
import com.app.model.User;
import com.app.web.Html;
import com.app.web.PasswordUtil;
import com.app.web.Web;
import java.io.IOException;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** Login accounts. ADMIN only. */
@WebServlet(urlPatterns = {"/users", "/users/new", "/users/edit"})
public class UserServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (!Web.requireRole(req, resp, Role.ADMIN)) {
            return;
        }
        try {
            switch (req.getServletPath()) {
                case "/users/new":
                    renderForm(req, resp, new User(), null);
                    break;
                case "/users/edit":
                    Integer id = Web.intParam(req, "id");
                    User u = id == null ? null : UserDao.findById(id);
                    if (u == null) {
                        Web.flash(req, "error", "User not found.");
                        Web.redirect(req, resp, "/users");
                    } else {
                        renderForm(req, resp, u, null);
                    }
                    break;
                default:
                    renderList(req, resp);
            }
        } catch (SQLException ex) {
            throw new ServletException(ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (!Web.requireRole(req, resp, Role.ADMIN)) {
            return;
        }
        try {
            if ("delete".equals(Web.param(req, "action"))) {
                delete(req, resp);
            } else {
                save(req, resp);
            }
        } catch (SQLException ex) {
            throw new ServletException(ex);
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        User me = Web.currentUser(req);
        Integer id = Web.intParam(req, "id");
        User u = new User();
        u.id = id == null ? 0 : id;
        boolean isNew = u.id == 0;
        if (!isNew && UserDao.findById(u.id) == null) {
            Web.flash(req, "error", "User not found.");
            Web.redirect(req, resp, "/users");
            return;
        }
        u.username = Web.param(req, "username");
        u.role = Role.parse(req.getParameter("role"));
        u.employeeId = Web.intParam(req, "employeeId");
        u.active = req.getParameter("active") != null;
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");

        Map<String, String> errors = new LinkedHashMap<>();
        if (!USERNAME.matcher(u.username).matches()) {
            errors.put("username", "3–50 characters: letters, digits, dot, dash or underscore.");
        } else if (UserDao.usernameTaken(u.username, u.id)) {
            errors.put("username", "This username is already taken.");
        }
        if (isNew && password.length() < 8) {
            errors.put("password", "Use at least 8 characters.");
        } else if (!isNew && !password.isEmpty() && password.length() < 8) {
            errors.put("password", "Use at least 8 characters, or leave blank to keep the current password.");
        }
        if (u.role == null) {
            errors.put("role", "Choose a role.");
            u.role = Role.EMPLOYEE;
        }
        if (u.employeeId != null) {
            Employee e = EmployeeDao.find(u.employeeId);
            if (e == null) {
                errors.put("employeeId", "That employee no longer exists.");
            } else if (e.username != null && !e.username.equalsIgnoreCase(currentUsername(u))) {
                errors.put("employeeId", "That employee already has a login (" + e.username + ").");
            }
        } else if (u.role == Role.EMPLOYEE) {
            errors.put("employeeId", "Employee logins must be linked to an employee record.");
        }
        // Admins cannot lock themselves out.
        if (u.id == me.id) {
            if (u.role != Role.ADMIN) {
                errors.put("role", "You cannot remove your own administrator role.");
                u.role = Role.ADMIN;
            }
            if (!u.active) {
                errors.put("active", "You cannot deactivate your own account.");
                u.active = true;
            }
        }

        if (!errors.isEmpty()) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderForm(req, resp, u, errors);
            return;
        }

        if (isNew) {
            u.passwordHash = PasswordUtil.hash(password);
            UserDao.insert(u);
            Web.flash(req, "success", "User \"" + u.username + "\" created.");
        } else {
            UserDao.update(u);
            if (!password.isEmpty()) {
                UserDao.updatePassword(u.id, PasswordUtil.hash(password));
            }
            Web.flash(req, "success", "User \"" + u.username + "\" updated"
                    + (password.isEmpty() ? "." : " and password reset."));
        }
        Web.redirect(req, resp, "/users");
    }

    /** The username stored in the DB for an existing user (to allow keeping its own employee link). */
    private static String currentUsername(User u) throws SQLException {
        if (u.id == 0) {
            return null;
        }
        User stored = UserDao.findById(u.id);
        return stored == null ? null : stored.username;
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        User me = Web.currentUser(req);
        Integer id = Web.intParam(req, "id");
        if (id != null && id == me.id) {
            Web.flash(req, "error", "You cannot delete your own account.");
        } else {
            User u = id == null ? null : UserDao.findById(id);
            if (u == null) {
                Web.flash(req, "error", "User not found.");
            } else {
                UserDao.delete(id);
                Web.flash(req, "success", "User \"" + u.username + "\" deleted. Their employee record was kept.");
            }
        }
        Web.redirect(req, resp, "/users");
    }

    private void renderList(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        User me = Web.currentUser(req);
        String ctx = req.getContextPath();
        List<User> users = UserDao.listAll();
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, HH:mm");

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"page-head\"><div><h1>Users</h1><p class=\"muted\">Who can sign in, and what they can do</p></div>")
          .append("<a class=\"btn\" href=\"").append(ctx).append("/users/new\">+ New user</a></div>");

        sb.append("<div class=\"roles-help\">")
          .append("<div>").append(Html.roleBadge(Role.ADMIN)).append(" Everything, including users and deleting employees</div>")
          .append("<div>").append(Html.roleBadge(Role.HR)).append(" View, add and edit employees</div>")
          .append("<div>").append(Html.roleBadge(Role.EMPLOYEE)).append(" Own profile only</div></div>");

        sb.append("<div class=\"card table-card\"><table><thead><tr>")
          .append("<th>Username</th><th>Role</th><th>Employee</th><th>Status</th><th>Last login</th>")
          .append("<th class=\"actions\">Actions</th></tr></thead><tbody>");
        for (User u : users) {
            sb.append("<tr><td class=\"strong\"><code>").append(Html.e(u.username)).append("</code>")
              .append(u.id == me.id ? " <span class=\"muted small\">(you)</span>" : "").append("</td>")
              .append("<td>").append(Html.roleBadge(u.role)).append("</td>")
              .append("<td>").append(u.employeeName == null ? "<span class=\"muted\">—</span>" : Html.e(u.employeeName)).append("</td>")
              .append("<td>").append(u.active ? "<span class=\"status on\">Active</span>" : "<span class=\"status off\">Disabled</span>").append("</td>")
              .append("<td class=\"muted\">").append(u.lastLogin == null ? "Never" : fmt.format(u.lastLogin)).append("</td>")
              .append("<td class=\"actions\"><a class=\"btn btn-sm btn-secondary\" href=\"").append(ctx)
              .append("/users/edit?id=").append(u.id).append("\">Edit</a>");
            if (u.id != me.id) {
                sb.append("<form method=\"post\" action=\"").append(ctx).append("/users\" ")
                  .append("onsubmit=\"return confirm('Delete this login? The employee record is kept.')\">")
                  .append(Web.csrfField(req))
                  .append("<input type=\"hidden\" name=\"action\" value=\"delete\">")
                  .append("<input type=\"hidden\" name=\"id\" value=\"").append(u.id).append("\">")
                  .append("<button class=\"btn btn-sm btn-danger\" type=\"submit\">Delete</button></form>");
            }
            sb.append("</td></tr>");
        }
        sb.append("</tbody></table></div>");
        Html.render(req, resp, "Users", "users", sb);
    }

    private void renderForm(HttpServletRequest req, HttpServletResponse resp, User u, Map<String, String> errors)
            throws IOException, SQLException {
        String ctx = req.getContextPath();
        boolean isNew = u.id == 0;
        List<Employee> linkable = EmployeeDao.withoutLogin(u.employeeId);

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"page-head\"><div><a class=\"back\" href=\"").append(ctx).append("/users\">← Users</a>")
          .append("<h1>").append(isNew ? "New user" : "Edit " + Html.e(u.username)).append("</h1></div></div>");
        if (errors != null && !errors.isEmpty()) {
            sb.append("<div class=\"alert alert-error\">Please fix the highlighted fields.</div>");
        }
        sb.append("<form class=\"card form\" method=\"post\" action=\"").append(ctx).append("/users\" novalidate>")
          .append(Web.csrfField(req))
          .append("<input type=\"hidden\" name=\"action\" value=\"save\">")
          .append("<input type=\"hidden\" name=\"id\" value=\"").append(u.id).append("\">")
          .append("<div class=\"form-grid\">")
          .append(Html.field("Username", "username", "text", u.username, errors,
                  "required maxlength=\"50\" autocomplete=\"off\""))
          .append(Html.field(isNew ? "Password" : "New password (leave blank to keep)", "password", "password", "",
                  errors, (isNew ? "required " : "") + "minlength=\"8\" autocomplete=\"new-password\""));

        // Role
        sb.append("<div class=\"field").append(errors != null && errors.containsKey("role") ? " has-error" : "")
          .append("\"><label for=\"f-role\">Access role</label><select id=\"f-role\" name=\"role\">");
        for (Role r : Role.values()) {
            sb.append("<option value=\"").append(r.name()).append("\"").append(r == u.role ? " selected" : "")
              .append(">").append(Html.e(r.label())).append("</option>");
        }
        sb.append("</select>").append(Html.errorFor(errors, "role")).append("</div>");

        // Linked employee
        sb.append("<div class=\"field").append(errors != null && errors.containsKey("employeeId") ? " has-error" : "")
          .append("\"><label for=\"f-employeeId\">Linked employee</label><select id=\"f-employeeId\" name=\"employeeId\">")
          .append("<option value=\"\">— None —</option>");
        for (Employee e : linkable) {
            sb.append("<option value=\"").append(e.id).append("\"")
              .append(u.employeeId != null && u.employeeId == e.id ? " selected" : "").append(">")
              .append(Html.e(e.name)).append(" · ").append(Html.e(e.email)).append("</option>");
        }
        sb.append("</select>").append(Html.errorFor(errors, "employeeId"))
          .append("<div class=\"hint\">Required for the Employee role. Only employees without a login are listed.</div></div>");

        // Active
        sb.append("<div class=\"field field-check").append(errors != null && errors.containsKey("active") ? " has-error" : "")
          .append("\"><label><input type=\"checkbox\" name=\"active\" value=\"1\"").append(u.active ? " checked" : "")
          .append("> Account is active (can sign in)</label>").append(Html.errorFor(errors, "active")).append("</div>");

        sb.append("</div><div class=\"form-actions\">")
          .append("<a class=\"btn btn-ghost\" href=\"").append(ctx).append("/users\">Cancel</a>")
          .append("<button class=\"btn\" type=\"submit\">").append(isNew ? "Create user" : "Save changes")
          .append("</button></div></form>");
        Html.render(req, resp, isNew ? "New user" : "Edit user", "users", sb);
    }
}
