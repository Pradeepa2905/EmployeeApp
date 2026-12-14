package com.app.servlet;

import com.app.dao.EmployeeDao;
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

/**
 * Employee records.
 * ADMIN and HR: list, search, add, edit. ADMIN only: delete.
 */
@WebServlet(urlPatterns = {"/employees", "/employees/new", "/employees/edit"})
public class EmployeeServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int PAGE_SIZE = 10;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (!Web.requireRole(req, resp, Role.ADMIN, Role.HR)) {
            return;
        }
        try {
            switch (req.getServletPath()) {
                case "/employees/new":
                    renderForm(req, resp, new Employee(), null);
                    break;
                case "/employees/edit":
                    Integer id = Web.intParam(req, "id");
                    Employee e = id == null ? null : EmployeeDao.find(id);
                    if (e == null) {
                        Web.flash(req, "error", "Employee not found.");
                        Web.redirect(req, resp, "/employees");
                    } else {
                        renderForm(req, resp, e, null);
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
        if (!Web.requireRole(req, resp, Role.ADMIN, Role.HR)) {
            return;
        }
        try {
            String action = Web.param(req, "action");
            if ("delete".equals(action)) {
                delete(req, resp);
            } else {
                save(req, resp);
            }
        } catch (SQLException ex) {
            throw new ServletException(ex);
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        Employee e = new Employee();
        Integer id = Web.intParam(req, "id");
        e.id = id == null ? 0 : id;
        e.name = Web.param(req, "name");
        e.email = Web.param(req, "email");
        e.contact = Web.param(req, "contact");
        e.age = Web.intParam(req, "age");
        e.designation = Web.param(req, "designation");

        if (e.id != 0 && EmployeeDao.find(e.id) == null) {
            Web.flash(req, "error", "Employee not found.");
            Web.redirect(req, resp, "/employees");
            return;
        }

        Map<String, String> errors = e.validate();
        if (!errors.containsKey("email") && EmployeeDao.emailTaken(e.email, e.id)) {
            errors.put("email", "Another employee already uses this email.");
        }
        if (!errors.isEmpty()) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderForm(req, resp, e, errors);
            return;
        }

        if (e.id == 0) {
            EmployeeDao.insert(e);
            Web.flash(req, "success", "Employee \"" + e.name + "\" added.");
        } else {
            EmployeeDao.update(e);
            Web.flash(req, "success", "Employee \"" + e.name + "\" updated.");
        }
        Web.redirect(req, resp, "/employees");
    }

    private void delete(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        if (!Web.requireRole(req, resp, Role.ADMIN)) {
            return;
        }
        Integer id = Web.intParam(req, "id");
        Employee e = id == null ? null : EmployeeDao.find(id);
        if (e == null) {
            Web.flash(req, "error", "Employee not found.");
        } else {
            EmployeeDao.delete(id);
            String note = e.username != null ? " Their login \"" + e.username + "\" is now unlinked." : "";
            Web.flash(req, "success", "Employee \"" + e.name + "\" deleted." + note);
        }
        Web.redirect(req, resp, "/employees");
    }

    private void renderList(HttpServletRequest req, HttpServletResponse resp) throws IOException, SQLException {
        User me = Web.currentUser(req);
        String ctx = req.getContextPath();
        String q = Web.param(req, "q");
        int total = EmployeeDao.count(q);
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        Integer pageParam = Web.intParam(req, "page");
        int page = pageParam == null ? 1 : Math.min(Math.max(1, pageParam), pages);
        List<Employee> rows = EmployeeDao.search(q, (page - 1) * PAGE_SIZE, PAGE_SIZE);
        boolean canDelete = me.hasRole(Role.ADMIN);

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"page-head\"><div><h1>Employees</h1><p class=\"muted\">")
          .append(total).append(total == 1 ? " record" : " records")
          .append(q.isEmpty() ? "" : " matching “" + Html.e(q) + "”").append("</p></div>")
          .append("<a class=\"btn\" href=\"").append(ctx).append("/employees/new\">+ Add employee</a></div>");

        sb.append("<form class=\"toolbar\" method=\"get\" action=\"").append(ctx).append("/employees\">")
          .append("<input type=\"search\" name=\"q\" value=\"").append(Html.e(q))
          .append("\" placeholder=\"Search name, email, contact or designation\" maxlength=\"100\">")
          .append("<button class=\"btn btn-secondary\" type=\"submit\">Search</button>");
        if (!q.isEmpty()) {
            sb.append("<a class=\"btn btn-ghost\" href=\"").append(ctx).append("/employees\">Clear</a>");
        }
        sb.append("</form>");

        sb.append("<div class=\"card table-card\"><table><thead><tr>")
          .append("<th>ID</th><th>Name</th><th>Email</th><th>Contact</th><th class=\"num\">Age</th>")
          .append("<th>Designation</th><th>Login</th><th class=\"actions\">Actions</th></tr></thead><tbody>");
        if (rows.isEmpty()) {
            sb.append("<tr><td colspan=\"8\" class=\"empty-row\">")
              .append(q.isEmpty() ? "No employees yet. Add the first one." : "No employees match your search.")
              .append("</td></tr>");
        }
        for (Employee e : rows) {
            sb.append("<tr><td class=\"muted\">#").append(e.id).append("</td>")
              .append("<td class=\"strong\">").append(Html.e(e.name)).append("</td>")
              .append("<td><a href=\"mailto:").append(Html.e(e.email)).append("\">").append(Html.e(e.email)).append("</a></td>")
              .append("<td>").append(Html.e(e.contact)).append("</td>")
              .append("<td class=\"num\">").append(e.age).append("</td>")
              .append("<td>").append(Html.e(e.designation)).append("</td>")
              .append("<td>").append(e.username == null ? "<span class=\"muted\">—</span>"
                      : "<code>" + Html.e(e.username) + "</code>").append("</td>")
              .append("<td class=\"actions\"><a class=\"btn btn-sm btn-secondary\" href=\"").append(ctx)
              .append("/employees/edit?id=").append(e.id).append("\">Edit</a>");
            if (canDelete) {
                sb.append("<form method=\"post\" action=\"").append(ctx).append("/employees\" ")
                  .append("onsubmit=\"return confirm('Delete this employee? This cannot be undone.')\">")
                  .append(Web.csrfField(req))
                  .append("<input type=\"hidden\" name=\"action\" value=\"delete\">")
                  .append("<input type=\"hidden\" name=\"id\" value=\"").append(e.id).append("\">")
                  .append("<button class=\"btn btn-sm btn-danger\" type=\"submit\">Delete</button></form>");
            }
            sb.append("</td></tr>");
        }
        sb.append("</tbody></table></div>");

        if (pages > 1) {
            String base = ctx + "/employees?q=" + Html.url(q) + "&amp;page=";
            sb.append("<nav class=\"pager\">");
            sb.append(page > 1 ? "<a class=\"btn btn-sm btn-secondary\" href=\"" + base + (page - 1) + "\">← Prev</a>"
                               : "<span class=\"btn btn-sm btn-secondary disabled\">← Prev</span>");
            sb.append("<span class=\"muted\">Page ").append(page).append(" of ").append(pages).append("</span>");
            sb.append(page < pages ? "<a class=\"btn btn-sm btn-secondary\" href=\"" + base + (page + 1) + "\">Next →</a>"
                                   : "<span class=\"btn btn-sm btn-secondary disabled\">Next →</span>");
            sb.append("</nav>");
        }
        Html.render(req, resp, "Employees", "employees", sb);
    }

    private void renderForm(HttpServletRequest req, HttpServletResponse resp, Employee e, Map<String, String> errors)
            throws IOException {
        String ctx = req.getContextPath();
        boolean isNew = e.id == 0;
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"page-head\"><div><a class=\"back\" href=\"").append(ctx).append("/employees\">← Employees</a>")
          .append("<h1>").append(isNew ? "Add employee" : "Edit " + Html.e(e.name)).append("</h1></div></div>");
        if (errors != null && !errors.isEmpty()) {
            sb.append("<div class=\"alert alert-error\">Please fix the highlighted fields.</div>");
        }
        sb.append("<form class=\"card form\" method=\"post\" action=\"").append(ctx).append("/employees\" novalidate>")
          .append(Web.csrfField(req))
          .append("<input type=\"hidden\" name=\"action\" value=\"save\">")
          .append("<input type=\"hidden\" name=\"id\" value=\"").append(e.id).append("\">")
          .append("<div class=\"form-grid\">")
          .append(Html.field("Full name", "name", "text", e.name, errors, "required maxlength=\"100\""))
          .append(Html.field("Email", "email", "email", e.email, errors, "required maxlength=\"150\""))
          .append(Html.field("Contact number", "contact", "tel", e.contact, errors, "required maxlength=\"20\""))
          .append(Html.field("Age", "age", "number", e.age == null ? "" : e.age.toString(), errors,
                  "required min=\"18\" max=\"100\""))
          .append(Html.field("Designation", "designation", "text", e.designation, errors,
                  "required maxlength=\"100\" placeholder=\"e.g. Software Engineer\""))
          .append("</div><div class=\"form-actions\">")
          .append("<a class=\"btn btn-ghost\" href=\"").append(ctx).append("/employees\">Cancel</a>")
          .append("<button class=\"btn\" type=\"submit\">").append(isNew ? "Add employee" : "Save changes")
          .append("</button></div></form>");
        if (!isNew && e.username != null) {
            sb.append("<p class=\"muted small\">Linked login: <code>").append(Html.e(e.username)).append("</code></p>");
        }
        Html.render(req, resp, isNew ? "Add employee" : "Edit employee", "employees", sb);
    }
}
