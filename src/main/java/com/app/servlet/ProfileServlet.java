package com.app.servlet;

import com.app.dao.EmployeeDao;
import com.app.dao.UserDao;
import com.app.model.Employee;
import com.app.model.User;
import com.app.web.Html;
import com.app.web.PasswordUtil;
import com.app.web.Web;
import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** Every logged-in user: view own details, update own email/contact, change password. */
@WebServlet("/profile")
public class ProfileServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        try {
            User me = Web.currentUser(req);
            Employee e = me.employeeId == null ? null : EmployeeDao.find(me.employeeId);
            render(req, resp, e, null, null);
        } catch (SQLException ex) {
            throw new ServletException(ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        User me = Web.currentUser(req);
        try {
            Employee current = me.employeeId == null ? null : EmployeeDao.find(me.employeeId);
            if ("password".equals(Web.param(req, "action"))) {
                changePassword(req, resp, me, current);
            } else {
                updateContact(req, resp, current);
            }
        } catch (SQLException ex) {
            throw new ServletException(ex);
        }
    }

    private void updateContact(HttpServletRequest req, HttpServletResponse resp, Employee current)
            throws IOException, SQLException {
        if (current == null) {
            Web.flash(req, "error", "Your login is not linked to an employee record.");
            Web.redirect(req, resp, "/profile");
            return;
        }
        current.email = Web.param(req, "email");
        current.contact = Web.param(req, "contact");
        Map<String, String> errors = new LinkedHashMap<>();
        current.validateContactDetails(errors);
        if (!errors.containsKey("email") && EmployeeDao.emailTaken(current.email, current.id)) {
            errors.put("email", "Another employee already uses this email.");
        }
        if (!errors.isEmpty()) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            render(req, resp, current, errors, null);
            return;
        }
        EmployeeDao.updateContactDetails(current.id, current.email, current.contact);
        Web.flash(req, "success", "Contact details updated.");
        Web.redirect(req, resp, "/profile");
    }

    private void changePassword(HttpServletRequest req, HttpServletResponse resp, User me, Employee current)
            throws IOException, SQLException {
        String oldPw = req.getParameter("currentPassword");
        String newPw = req.getParameter("newPassword");
        String confirm = req.getParameter("confirmPassword");
        Map<String, String> errors = new LinkedHashMap<>();
        if (!PasswordUtil.verify(oldPw, me.passwordHash)) {
            errors.put("currentPassword", "Current password is incorrect.");
        }
        if (newPw == null || newPw.length() < 8) {
            errors.put("newPassword", "Use at least 8 characters.");
        } else if (newPw.equals(oldPw)) {
            errors.put("newPassword", "Choose a password different from the current one.");
        }
        if (newPw != null && !newPw.equals(confirm)) {
            errors.put("confirmPassword", "Passwords do not match.");
        }
        if (!errors.isEmpty()) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            render(req, resp, current, null, errors);
            return;
        }
        UserDao.updatePassword(me.id, PasswordUtil.hash(newPw));
        Web.flash(req, "success", "Password changed.");
        Web.redirect(req, resp, "/profile");
    }

    private void render(HttpServletRequest req, HttpServletResponse resp, Employee e,
                        Map<String, String> contactErrors, Map<String, String> pwErrors) throws IOException {
        User me = Web.currentUser(req);
        String ctx = req.getContextPath();
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"page-head\"><div><h1>My profile</h1></div></div><div class=\"grid-2\">");

        // Account + employee details
        sb.append("<section class=\"card\"><div class=\"card-head\"><h2>Account</h2></div><dl class=\"details\">")
          .append("<dt>Username</dt><dd><code>").append(Html.e(me.username)).append("</code></dd>")
          .append("<dt>Access role</dt><dd>").append(Html.roleBadge(me.role)).append("</dd></dl>");
        if (e != null) {
            sb.append("<div class=\"card-head\"><h2>Employee record</h2></div>").append(detailsList(e));
        } else {
            sb.append("<p class=\"muted\">This login is not linked to an employee record.</p>");
        }
        sb.append("</section><div class=\"stack\">");

        // Contact details form
        if (e != null) {
            sb.append("<form class=\"card form\" method=\"post\" action=\"").append(ctx).append("/profile\" novalidate>")
              .append("<div class=\"card-head\"><h2>Contact details</h2></div>")
              .append(Web.csrfField(req)).append("<input type=\"hidden\" name=\"action\" value=\"contact\">")
              .append(Html.field("Email", "email", "email", e.email, contactErrors, "required maxlength=\"150\""))
              .append(Html.field("Contact number", "contact", "tel", e.contact, contactErrors, "required maxlength=\"20\""))
              .append("<div class=\"form-actions\"><button class=\"btn\" type=\"submit\">Save</button></div></form>");
        }

        // Password form
        sb.append("<form class=\"card form\" method=\"post\" action=\"").append(ctx).append("/profile\" novalidate>")
          .append("<div class=\"card-head\"><h2>Change password</h2></div>")
          .append(Web.csrfField(req)).append("<input type=\"hidden\" name=\"action\" value=\"password\">")
          .append(Html.field("Current password", "currentPassword", "password", "", pwErrors,
                  "required autocomplete=\"current-password\""))
          .append(Html.field("New password", "newPassword", "password", "", pwErrors,
                  "required minlength=\"8\" autocomplete=\"new-password\""))
          .append(Html.field("Confirm new password", "confirmPassword", "password", "", pwErrors,
                  "required autocomplete=\"new-password\""))
          .append("<div class=\"form-actions\"><button class=\"btn\" type=\"submit\">Change password</button></div></form>");

        sb.append("</div></div>");
        Html.render(req, resp, "My profile", "profile", sb);
    }

    /** Read-only definition list of an employee's details (also used on the dashboard). */
    static String detailsList(Employee e) {
        return "<dl class=\"details\">"
                + "<dt>Name</dt><dd>" + Html.e(e.name) + "</dd>"
                + "<dt>Employee ID</dt><dd>#" + e.id + "</dd>"
                + "<dt>Designation</dt><dd>" + Html.e(e.designation) + "</dd>"
                + "<dt>Email</dt><dd>" + Html.e(e.email) + "</dd>"
                + "<dt>Contact</dt><dd>" + Html.e(e.contact) + "</dd>"
                + "<dt>Age</dt><dd>" + e.age + "</dd></dl>";
    }
}
