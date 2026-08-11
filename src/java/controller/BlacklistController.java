package controller;

import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistException;
import dao.BlacklistJpaController.BlacklistRecord;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.InputValidator;
import utils.JpaFactory;
import utils.SessionManager;

/** Staff-facing CRUD API for the parking blacklist. */
@WebServlet(name = "BlacklistController", urlPatterns = { "/api/v1/blacklist", "/api/v1/blacklist/*" })
public class BlacklistController extends HttpServlet {

    private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";
    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());
    private final BlacklistJpaController blacklist = JpaFactory.getBlacklistController();

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        if (authenticate(request, response) == null) {
            return;
        }
        try {
            List<BlacklistRecord> records = blacklist.findAll();
            StringBuilder json = new StringBuilder("{\"success\":true,\"entries\":[");
            for (int index = 0; index < records.size(); index++) {
                if (index > 0) json.append(',');
                appendRecord(json, records.get(index));
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (RuntimeException exception) {
            log("Unable to load blacklist", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to load the blacklist.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        Integer staffId = authenticate(request, response);
        if (staffId == null) {
            return;
        }

        String action = request.getPathInfo();
        if (action == null || action.isEmpty() || "/".equals(action)) {
            handleCreate(request, response, staffId.intValue());
        } else if ("/update".equals(action)) {
            handleUpdate(request, response, staffId.intValue());
        } else if ("/delete".equals(action)) {
            handleDelete(request, response, staffId.intValue());
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        if (!validate(request, response)) {
            return;
        }
        try {
            BlacklistRecord record = blacklist.create(request.getParameter("customerName"),
                    request.getParameter("email"), request.getParameter("licensePlate"),
                    request.getParameter("reason"), staffId);
            response.setStatus(HttpServletResponse.SC_CREATED);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"Customer added to blacklist.\",\"entry\":");
            appendRecord(json, record);
            response.getWriter().write(json.append('}').toString());
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to create blacklist entry", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to add this customer to the blacklist.");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        Integer blacklistId = parsePositiveId(request.getParameter("blacklistId"));
        if (blacklistId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_ID", "Invalid blacklist ID.");
            return;
        }
        if (!validate(request, response)) {
            return;
        }
        try {
            BlacklistRecord record = blacklist.update(blacklistId.intValue(),
                    request.getParameter("customerName"), request.getParameter("email"),
                    request.getParameter("licensePlate"), request.getParameter("reason"), staffId);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"Blacklist entry updated.\",\"entry\":");
            appendRecord(json, record);
            response.getWriter().write(json.append('}').toString());
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to update blacklist entry", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to update this blacklist entry.");
        }
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        Integer blacklistId = parsePositiveId(request.getParameter("blacklistId"));
        if (blacklistId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_ID", "Invalid blacklist ID.");
            return;
        }
        try {
            if (!blacklist.delete(blacklistId.intValue(), staffId)) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND",
                        "Blacklist entry was not found.");
                return;
            }
            response.getWriter().write("{\"success\":true,\"message\":\"Customer removed from blacklist.\"}");
        } catch (RuntimeException exception) {
            log("Unable to delete blacklist entry", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to remove this blacklist entry.");
        }
    }

    private boolean validate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String name = trim(request.getParameter("customerName"));
        String email = trim(request.getParameter("email"));
        String plate = trim(request.getParameter("licensePlate"));
        String reason = trim(request.getParameter("reason"));
        if (name == null || name.length() > 100 || !InputValidator.isValidVietnameseName(name)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_NAME",
                    "Enter a valid customer name.");
            return false;
        }
        if (email == null && plate == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "IDENTIFIER_REQUIRED",
                    "Enter at least an email address or a license plate.");
            return false;
        }
        if (email != null && (email.length() > 255 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_EMAIL",
                    "Enter a valid email address.");
            return false;
        }
        if (plate != null && (plate.length() > 20 || !InputValidator.isValidLicensePlate(plate))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_LICENSE_PLATE",
                    "Enter a valid Vietnamese license plate.");
            return false;
        }
        if (reason != null && reason.length() > 1000) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REASON",
                    "Reason must be 1,000 characters or fewer.");
            return false;
        }
        return true;
    }

    private Integer authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions, "manager", "staff");
        if (token == null) {
            return null;
        }
        try {
            return Integer.valueOf(sessions.getStaffIdByToken(token));
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED", "Invalid staff session.");
            return null;
        }
    }

    private void appendRecord(StringBuilder json, BlacklistRecord record) {
        json.append('{').append("\"blacklistId\":").append(record.getBlacklistId()).append(',');
        appendString(json, "customerName", record.getCustomerName()).append(',');
        appendString(json, "email", record.getEmail()).append(',');
        appendString(json, "licensePlate", record.getLicensePlate()).append(',');
        appendString(json, "reason", record.getReason()).append(',');
        json.append("\"createdByStaffId\":").append(nullableNumber(record.getCreatedByStaffId())).append(',');
        appendString(json, "createdByName", record.getCreatedByName()).append(',');
        appendString(json, "createdAt", formatDate(record.getCreatedAt())).append(',');
        json.append("\"updatedByStaffId\":").append(nullableNumber(record.getUpdatedByStaffId())).append(',');
        appendString(json, "updatedByName", record.getUpdatedByName()).append(',');
        appendString(json, "updatedAt", formatDate(record.getUpdatedAt()));
        json.append('}');
    }

    private StringBuilder appendString(StringBuilder json, String key, String value) {
        json.append('"').append(key).append("\":");
        if (value == null) {
            return json.append("null");
        }
        return json.append('"').append(escapeJson(value)).append('"');
    }

    private String nullableNumber(Integer value) {
        return value == null ? "null" : String.valueOf(value);
    }

    private String formatDate(java.util.Date value) {
        return value == null ? null : new SimpleDateFormat(DATE_PATTERN, Locale.ROOT).format(value);
    }

    private void writeBlacklistError(HttpServletResponse response, BlacklistException exception)
            throws IOException {
        int status = "NOT_FOUND".equals(exception.getCode())
                ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_CONFLICT;
        writeError(response, status, exception.getCode(), exception.getMessage());
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"errorCode\":\"" + escapeJson(code)
                + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private Integer parsePositiveId(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (Exception exception) {
            return null;
        }
    }

    private String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }
}
