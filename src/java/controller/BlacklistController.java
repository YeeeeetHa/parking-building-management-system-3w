package controller;

import dao.StaffJpaController;
import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistException;
import dao.BlacklistJpaController.BlacklistRecord;
import dao.BlacklistJpaController.BlacklistReportRecord;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.InputValidator;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Parking blacklist API ({@code /api/v1/blacklist}, {@code /api/v1/blacklist-reports}).
 * Gate staff submit reports; managers and admins review them and own all mutations
 * of the effective blacklist.
 */
@WebServlet(name = "BlacklistController", urlPatterns = {
    "/api/v1/blacklist",
    "/api/v1/blacklist/*",
    "/api/v1/blacklist-reports",
    "/api/v1/blacklist-reports/*"
})
public class BlacklistController extends BaseHttpServlet {

    private final SessionManager sessions = new SessionManager(JpaFactory.get(StaffJpaController.class));
    private final BlacklistJpaController blacklist = JpaFactory.get(BlacklistJpaController.class);

    @Override protected String getAllowedMethods() { return "GET, POST, PUT, DELETE, OPTIONS"; }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }
        String sp = request.getServletPath();
        String[] segs = pathSegments(request);
        try {
            if ("/api/v1/blacklist-reports".equals(sp)) {
                if (segs.length != 0) {
                    JsonResponse.errorCode(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
                    return;
                }
                List<BlacklistReportRecord> reports = !auth.canReview()
                        ? blacklist.findReports(auth.staffId)
                        : blacklist.findReports(null);
                JsonResponse.ok(response, "reports", reports);
                return;
            }
            if (!"/api/v1/blacklist".equals(sp) || segs.length != 0) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
                return;
            }
            List<BlacklistRecord> entries = new ArrayList<>(blacklist.findAll());
            JsonResponse.ok(response, "entries", entries, "debts", Collections.emptyList());
        } catch (RuntimeException exception) {
            log("Unable to load blacklist", exception);
            JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to load the blacklist.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;
        String[] segs = pathSegments(request);
        if (!"/api/v1/blacklist".equals(request.getServletPath()) || segs.length != 1) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
            return;
        }
        if (!requireReviewer(auth, response)) return;
        handleUpdate(request, response, auth.staffId, segs[0]);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;
        String[] segs = pathSegments(request);
        if (!"/api/v1/blacklist".equals(request.getServletPath()) || segs.length != 1) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
            return;
        }
        if (!requireReviewer(auth, response)) return;
        handleDelete(response, auth.staffId, segs[0]);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        String sp = request.getServletPath();
        String[] segs = pathSegments(request);
        if ("/api/v1/blacklist".equals(sp) && segs.length == 0) {
            if (!requireReviewer(auth, response)) return;
            handleCreate(request, response, auth.staffId);
        } else if ("/api/v1/blacklist-reports".equals(sp) && segs.length == 0) {
            handleCreateReport(request, response, auth.staffId);
        } else if ("/api/v1/blacklist-reports".equals(sp) && segs.length == 2
                && ("approve".equalsIgnoreCase(segs[1]) || "reject".equalsIgnoreCase(segs[1]))) {
            if (!requireReviewer(auth, response)) return;
            handleReviewReport(request, response, auth.staffId, segs[0], segs[1].toUpperCase(Locale.ROOT));
        } else {
            JsonResponse.errorCode(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
        }
    }

    private PayloadParams parsePayload(HttpServletRequest request) throws IOException {
        String raw = readBody(request);
        return new PayloadParams(request, parseJsonObject(raw), parseFormBody(raw));
    }

    private void handleCreateReport(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        PayloadParams p = parsePayload(request);
        if (!validateReport(p, response)) {
            return;
        }
        try {
            BlacklistReportRecord report = blacklist.createReport(
                    p.get("customerName"), p.get("email"),
                    p.get("licensePlate"), p.get("reason"),
                    p.get("evidenceUrl"), staffId);
            JsonResponse.created(response, "message", "Violation report submitted for review.", "report", report);
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to create blacklist report", exception);
            JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to submit this blacklist report.");
        }
    }

    private void handleReviewReport(HttpServletRequest request, HttpServletResponse response,
            int staffId, String reportIdRaw, String decision) throws IOException {
        Integer reportId = parsePositiveInt(reportIdRaw);
        PayloadParams p = parsePayload(request);
        String reviewNote = p.get("reviewNote");
        if (reportId == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REPORT_ID",
                    "Invalid blacklist report ID.");
            return;
        }
        if (!"APPROVE".equalsIgnoreCase(decision) && !"REJECT".equalsIgnoreCase(decision)) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_DECISION",
                    "Decision must be APPROVE or REJECT.");
            return;
        }
        if ("REJECT".equalsIgnoreCase(decision) && reviewNote == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "REVIEW_NOTE_REQUIRED",
                    "A rejection reason is required.");
            return;
        }
        if (reviewNote != null && reviewNote.length() > 1000) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REVIEW_NOTE",
                    "Review note must be 1,000 characters or fewer.");
            return;
        }
        try {
            boolean approve = "APPROVE".equalsIgnoreCase(decision);
            BlacklistReportRecord report = blacklist.reviewReport(
                    reportId.intValue(), approve, reviewNote, staffId);
            JsonResponse.ok(response, "message", approve ? "Report approved and blacklist enforced."
                    : "Report rejected without changing the blacklist.", "report", report);
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to review blacklist report", exception);
            JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to review this blacklist report.");
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        PayloadParams p = parsePayload(request);
        if (!validate(p, response)) {
            return;
        }
        try {
            BlacklistRecord record = blacklist.create(p.get("customerName"),
                    p.get("email"), p.get("licensePlate"),
                    p.get("reason"), staffId);
            JsonResponse.created(response, "message", "Customer added to blacklist.", "entry", record);
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to create blacklist entry", exception);
            JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to add this customer to the blacklist.");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, int staffId, String idRaw)
            throws IOException {
        Integer blacklistId = parsePositiveInt(idRaw);
        if (blacklistId == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_ID", "Invalid blacklist ID.");
            return;
        }
        PayloadParams p = parsePayload(request);
        if (!validate(p, response)) {
            return;
        }
        try {
            BlacklistRecord record = blacklist.update(blacklistId.intValue(),
                    p.get("customerName"), p.get("email"),
                    p.get("licensePlate"), p.get("reason"), staffId);
            JsonResponse.ok(response, "message", "Blacklist entry updated.", "entry", record);
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to update blacklist entry", exception);
            JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to update this blacklist entry.");
        }
    }

    private void handleDelete(HttpServletResponse response, int staffId, String rawId)
            throws IOException {
        Integer blacklistId = parsePositiveInt(rawId);

        if (blacklistId == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_ID", "Invalid blacklist ID.");
            return;
        }

        try {
            if (!blacklist.delete(blacklistId.intValue(), staffId)) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND",
                        "Blacklist entry was not found.");
                return;
            }
            JsonResponse.ok(response, "message", "Customer removed from blacklist.");
        } catch (RuntimeException exception) {
            log("Unable to delete blacklist entry", exception);
            JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to remove this blacklist entry.");
        }
    }

    private boolean validate(PayloadParams p, HttpServletResponse response) throws IOException {
        String name = p.get("customerName");
        String email = p.get("email");
        String plate = p.get("licensePlate");
        String reason = p.get("reason");
        if (name == null || name.length() > 100 || !InputValidator.isValidVietnameseName(name)) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_NAME",
                    "Enter a valid customer name.");
            return false;
        }
        if (email == null && plate == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "IDENTIFIER_REQUIRED",
                    "Enter at least an email address or a license plate.");
            return false;
        }
        if (email != null && (email.length() > 255 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_EMAIL",
                    "Enter a valid email address.");
            return false;
        }
        if (plate != null && (plate.length() > 20 || !InputValidator.isValidLicensePlate(plate))) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_LICENSE_PLATE",
                    "Enter a valid Vietnamese license plate.");
            return false;
        }
        if (reason != null && reason.length() > 1000) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REASON",
                    "Reason must be 1,000 characters or fewer.");
            return false;
        }
        return true;
    }

    private boolean validateReport(PayloadParams p, HttpServletResponse response) throws IOException {
        if (!validate(p, response)) {
            return false;
        }
        String reason = p.get("reason");
        String evidenceUrl = p.get("evidenceUrl");
        if (reason == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "REASON_REQUIRED",
                    "A violation reason is required.");
            return false;
        }
        if (evidenceUrl != null && (evidenceUrl.length() > 2000
                || !evidenceUrl.matches("(?i)^https?://[^\\s]+$"))) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_EVIDENCE_URL",
                    "Evidence must be a valid HTTP or HTTPS URL no longer than 2,000 characters.");
            return false;
        }
        return true;
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions,
                "admin", "manager", "staff", "attendant");
        if (token == null) {
            return null;
        }
        try {
            int staffId = Integer.parseInt(sessions.getStaffIdByToken(token));
            String role = sessions.getRoleByToken(token);
            return new AuthContext(staffId, role == null ? "" : role.trim().toLowerCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "Invalid staff session.");
            return null;
        }
    }

    private boolean requireReviewer(AuthContext auth, HttpServletResponse response) throws IOException {
        if (auth.canReview()) {
            return true;
        }
        JsonResponse.errorCode(response, HttpServletResponse.SC_FORBIDDEN, "REVIEWER_REQUIRED",
                "Only managers or administrators may view violation requests or change the effective blacklist.");
        return false;
    }

    private void writeBlacklistError(HttpServletResponse response, BlacklistException exception)
            throws IOException {
        int status = "NOT_FOUND".equals(exception.getCode())
                || "REPORT_NOT_FOUND".equals(exception.getCode())
                ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_CONFLICT;
        JsonResponse.errorCode(response, status, exception.getCode(), exception.getMessage());
    }

    private String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private final class PayloadParams {
        private final HttpServletRequest request;
        private final com.google.gson.JsonObject json;
        private final Map<String, String> form;

        private PayloadParams(HttpServletRequest request, com.google.gson.JsonObject json, Map<String, String> form) {
            this.request = request;
            this.json = json;
            this.form = form;
        }

        private String get(String key) {
            return trim(extractParam(request, json, form, key));
        }
    }

    private static final class AuthContext {
        private final int staffId;
        private final String role;

        private AuthContext(int staffId, String role) {
            this.staffId = staffId;
            this.role = role;
        }

        private boolean canReview() {
            return "admin".equals(role) || "manager".equals(role);
        }
    }
}
