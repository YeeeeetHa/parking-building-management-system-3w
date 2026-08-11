package controller;

import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistRecord;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.JpaFactory;

/** Public, read-only identifier check used by booking forms. */
@WebServlet(name = "BlacklistCheckController", urlPatterns = { "/api/v1/public/blacklist-check" })
public class BlacklistCheckController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final String SUPPORT_PHONE = "0813583888";
    private final BlacklistJpaController blacklist = JpaFactory.getBlacklistController();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        String email = trim(request.getParameter("email"));
        String licensePlate = trim(request.getParameter("licensePlate"));

        if (email == null && licensePlate == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Enter an email address or license plate to check.");
            return;
        }
        if (email != null && (email.length() > 255 || !email.matches(EMAIL_PATTERN))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Enter a valid email address.");
            return;
        }
        if (licensePlate != null && licensePlate.length() > 20) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Enter a valid license plate.");
            return;
        }

        try {
            BlacklistRecord emailMatch = email == null ? null : blacklist.findMatch(email, null);
            BlacklistRecord licensePlateMatch = licensePlate == null
                    ? null : blacklist.findMatch(null, licensePlate);
            boolean emailBlacklisted = emailMatch != null;
            boolean licensePlateBlacklisted = licensePlateMatch != null;
            response.getWriter().write("{\"success\":true,\"emailBlacklisted\":"
                    + emailBlacklisted + ",\"licensePlateBlacklisted\":"
                    + licensePlateBlacklisted
                    + ",\"emailDetails\":" + detailsJson(emailMatch)
                    + ",\"licensePlateDetails\":" + detailsJson(licensePlateMatch)
                    + "}");
        } catch (RuntimeException exception) {
            log("Unable to check blacklist identifiers", exception);
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Unable to verify blacklist status right now.");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Cache-Control", "no-store");
    }

    private void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\""
                + escapeJson(message) + "\"}");
    }

    private String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String detailsJson(BlacklistRecord record) {
        if (record == null) {
            return "null";
        }
        String reason = trim(record.getReason());
        return "{\"reason\":\"" + escapeJson(reason == null
                ? "No specific reason was provided by parking staff." : reason)
                + "\",\"supportPhone\":\"" + SUPPORT_PHONE + "\"}";
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }
}
