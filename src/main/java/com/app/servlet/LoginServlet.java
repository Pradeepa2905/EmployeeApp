package com.app.servlet;

import com.app.dao.UserDao;
import com.app.model.User;
import com.app.web.Html;
import com.app.web.PasswordUtil;
import com.app.web.Web;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession s = req.getSession(false);
        if (s != null && s.getAttribute(Web.SESSION_USER_ID) != null) {
            Web.redirect(req, resp, "/dashboard");
            return;
        }
        render(req, resp, "", null);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String username = Web.param(req, "username");
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");

        if (username.isEmpty() || password.isEmpty()) {
            render(req, resp, username, "Enter your username and password.");
            return;
        }

        User user;
        try {
            user = UserDao.findByUsername(username);
        } catch (SQLException e) {
            log("Login lookup failed", e);
            render(req, resp, username, "The database is unavailable. Please try again later.");
            return;
        }

        boolean ok = PasswordUtil.verify(password, user == null ? PasswordUtil.DUMMY_HASH : user.passwordHash);
        if (user == null || !ok) {
            render(req, resp, username, "Invalid username or password.");
            return;
        }
        if (!user.active) {
            render(req, resp, username, "This account is disabled. Contact your administrator.");
            return;
        }

        // New session id after login prevents session fixation.
        HttpSession old = req.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = req.getSession(true);
        session.setAttribute(Web.SESSION_USER_ID, user.id);
        try {
            UserDao.touchLastLogin(user.id);
        } catch (SQLException e) {
            log("Could not record last login", e);
        }
        Web.redirect(req, resp, "/dashboard");
    }

    private void render(HttpServletRequest req, HttpServletResponse resp, String username, String error)
            throws IOException {
        String ctx = req.getContextPath();
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"auth\"><div class=\"card auth-card\">")
          .append("<div class=\"auth-head\"><span class=\"logo logo-lg\">E</span>")
          .append("<h1>EmployeeApp</h1><p class=\"muted\">Sign in to continue</p></div>");
        if (error != null) {
            sb.append("<div class=\"alert alert-error\">").append(Html.e(error)).append("</div>");
        }
        sb.append("<form method=\"post\" action=\"").append(ctx).append("/login\" class=\"stack\">")
          .append(Html.field("Username", "username", "text", username, null,
                  "autocomplete=\"username\" required autofocus maxlength=\"50\""))
          .append(Html.field("Password", "password", "password", "", null,
                  "autocomplete=\"current-password\" required"))
          .append("<button class=\"btn btn-block\" type=\"submit\">Sign in</button></form></div></div>");
        if (error != null) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        }
        Html.renderBare(req, resp, "Sign in", sb);
    }
}
