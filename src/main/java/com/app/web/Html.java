package com.app.web;

import com.app.model.Role;
import com.app.model.User;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** HTML escaping, the shared page layout and small form widgets. */
public final class Html {

    private Html() {
    }

    /** Escape text for safe use in HTML content and quoted attributes. */
    public static String e(Object value) {
        if (value == null) {
            return "";
        }
        String s = value.toString();
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static String url(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /** Writes a full page with the top navigation for the logged-in user. */
    public static void render(HttpServletRequest req, HttpServletResponse resp, String title,
                              String activeNav, CharSequence content) throws IOException {
        String ctx = req.getContextPath();
        User u = Web.currentUser(req);
        StringBuilder sb = new StringBuilder(4096);
        head(sb, ctx, title);
        sb.append("<body>");
        if (u != null) {
            sb.append("<header class=\"topbar\"><div class=\"topbar-inner\">")
              .append("<a class=\"brand\" href=\"").append(ctx).append("/dashboard\">")
              .append("<span class=\"logo\">E</span>EmployeeApp</a><nav class=\"nav\">");
            navLink(sb, ctx, "/dashboard", "Dashboard", "dashboard", activeNav);
            if (u.hasRole(Role.ADMIN, Role.HR)) {
                navLink(sb, ctx, "/employees", "Employees", "employees", activeNav);
            }
            if (u.hasRole(Role.ADMIN)) {
                navLink(sb, ctx, "/users", "Users", "users", activeNav);
            }
            navLink(sb, ctx, "/profile", "My Profile", "profile", activeNav);
            sb.append("</nav><div class=\"who\">")
              .append("<span class=\"who-name\">").append(e(u.username)).append("</span>")
              .append(roleBadge(u.role))
              .append("<form method=\"post\" action=\"").append(ctx).append("/logout\">")
              .append(Web.csrfField(req))
              .append("<button class=\"btn btn-ghost btn-sm\" type=\"submit\">Log out</button></form>")
              .append("</div></div></header>");
        }
        sb.append("<main class=\"container\">").append(Web.takeFlashHtml(req)).append(content).append("</main>");
        sb.append("</body></html>");
        write(resp, sb);
    }

    /** A page without navigation (login screen). */
    public static void renderBare(HttpServletRequest req, HttpServletResponse resp, String title,
                                  CharSequence content) throws IOException {
        StringBuilder sb = new StringBuilder(2048);
        head(sb, req.getContextPath(), title);
        sb.append("<body class=\"bare\">").append(content).append("</body></html>");
        write(resp, sb);
    }

    public static String roleBadge(Role role) {
        if (role == null) {
            return "";
        }
        return "<span class=\"badge badge-" + role.name().toLowerCase() + "\">" + e(role.label()) + "</span>";
    }

    /** A labelled input with optional inline error. */
    public static String field(String label, String name, String type, String value,
                               Map<String, String> errors, String attrs) {
        String err = errors == null ? null : errors.get(name);
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"field").append(err != null ? " has-error" : "").append("\">")
          .append("<label for=\"f-").append(name).append("\">").append(e(label)).append("</label>")
          .append("<input id=\"f-").append(name).append("\" name=\"").append(name)
          .append("\" type=\"").append(type).append("\" value=\"").append(e(value)).append("\" ")
          .append(attrs == null ? "" : attrs).append(">");
        if (err != null) {
            sb.append("<div class=\"error\">").append(e(err)).append("</div>");
        }
        return sb.append("</div>").toString();
    }

    public static String errorFor(Map<String, String> errors, String name) {
        String err = errors == null ? null : errors.get(name);
        return err == null ? "" : "<div class=\"error\">" + e(err) + "</div>";
    }

    private static void head(StringBuilder sb, String ctx, String title) {
        sb.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\">")
          .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
          .append("<title>").append(e(title)).append(" · EmployeeApp</title>")
          .append("<link rel=\"stylesheet\" href=\"").append(ctx).append("/css/app.css\"></head>");
    }

    private static void navLink(StringBuilder sb, String ctx, String path, String label, String key, String active) {
        sb.append("<a href=\"").append(ctx).append(path).append("\"")
          .append(key.equals(active) ? " class=\"active\"" : "").append(">").append(label).append("</a>");
    }

    private static void write(HttpServletResponse resp, CharSequence html) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        resp.getWriter().write(html.toString());
    }
}
