package com.app.web;

import com.app.model.Role;
import com.app.model.User;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** Request/session helpers shared by all servlets. */
public final class Web {
    public static final String SESSION_USER_ID = "userId";
    static final String REQUEST_USER = "currentUser";
    private static final String CSRF = "csrfToken";
    private static final String FLASH_TYPE = "flashType";
    private static final String FLASH_MSG = "flashMsg";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Web() {
    }

    /** The logged-in user, loaded fresh from the DB by {@link AuthFilter}. */
    public static User currentUser(HttpServletRequest req) {
        return (User) req.getAttribute(REQUEST_USER);
    }

    /**
     * Returns true if the current user has one of the roles. Otherwise
     * renders a 403 page and returns false.
     */
    public static boolean requireRole(HttpServletRequest req, HttpServletResponse resp, Role... roles)
            throws IOException {
        User u = currentUser(req);
        if (u != null && u.hasRole(roles)) {
            return true;
        }
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        Html.render(req, resp, "Access denied", "",
                "<div class=\"card empty\"><h2>Access denied</h2>"
                + "<p class=\"muted\">Your role does not allow access to this page.</p>"
                + "<a class=\"btn\" href=\"" + req.getContextPath() + "/dashboard\">Back to dashboard</a></div>");
        return false;
    }

    // ---- CSRF ---------------------------------------------------------

    public static String csrfToken(HttpServletRequest req) {
        HttpSession s = req.getSession();
        String token = (String) s.getAttribute(CSRF);
        if (token == null) {
            byte[] b = new byte[24];
            RANDOM.nextBytes(b);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            s.setAttribute(CSRF, token);
        }
        return token;
    }

    public static String csrfField(HttpServletRequest req) {
        return "<input type=\"hidden\" name=\"_csrf\" value=\"" + csrfToken(req) + "\">";
    }

    static boolean csrfValid(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        String expected = s == null ? null : (String) s.getAttribute(CSRF);
        String given = req.getParameter("_csrf");
        return expected != null && given != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                                         given.getBytes(StandardCharsets.UTF_8));
    }

    // ---- Flash messages (survive one redirect) ------------------------

    public static void flash(HttpServletRequest req, String type, String message) {
        HttpSession s = req.getSession();
        s.setAttribute(FLASH_TYPE, type);
        s.setAttribute(FLASH_MSG, message);
    }

    static String takeFlashHtml(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        if (s == null || s.getAttribute(FLASH_MSG) == null) {
            return "";
        }
        String type = (String) s.getAttribute(FLASH_TYPE);
        String msg = (String) s.getAttribute(FLASH_MSG);
        s.removeAttribute(FLASH_TYPE);
        s.removeAttribute(FLASH_MSG);
        return "<div class=\"alert alert-" + Html.e(type) + "\">" + Html.e(msg) + "</div>";
    }

    // ---- Parameters ---------------------------------------------------

    /** Trimmed parameter, never null. */
    public static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    public static Integer intParam(HttpServletRequest req, String name) {
        try {
            return Integer.valueOf(param(req, name));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }
}
