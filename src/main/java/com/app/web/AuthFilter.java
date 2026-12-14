package com.app.web;

import com.app.dao.UserDao;
import com.app.model.User;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * Every request except the login page and static files needs a logged-in,
 * active user. The user is re-read from the DB on each request so role
 * changes and deactivation take effect immediately. POSTs need a CSRF token.
 */
@WebFilter("/*")
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        req.setCharacterEncoding("UTF-8");

        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("X-Frame-Options", "DENY");
        resp.setHeader("Referrer-Policy", "same-origin");

        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/css/") || path.equals("/favicon.ico")) {
            chain.doFilter(req, resp);
            return;
        }
        resp.setHeader("Cache-Control", "no-store");

        if (path.equals("/login")) {
            chain.doFilter(req, resp);
            return;
        }

        HttpSession session = req.getSession(false);
        Integer userId = session == null ? null : (Integer) session.getAttribute(Web.SESSION_USER_ID);
        User user = null;
        if (userId != null) {
            try {
                user = UserDao.findById(userId);
            } catch (SQLException e) {
                throw new ServletException("Could not load user", e);
            }
        }
        if (user == null || !user.active || user.role == null) {
            if (session != null) {
                session.invalidate();
            }
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        if ("POST".equalsIgnoreCase(req.getMethod()) && !Web.csrfValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing form token. Reload the page and try again.");
            return;
        }

        req.setAttribute(Web.REQUEST_USER, user);
        chain.doFilter(req, resp);
    }
}
