package controller.feedback;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Locale;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.DamageincidentJpaController;
import dao.FeedbackJpaController;
import utils.SessionManager;
import dto.Damageincident;
import dto.Feedback;
import dto.Staff;

import utils.AuthUtils;
import utils.JpaFactory;

/**
 * Escalates customer feedback into an infrastructure damage incident.
 *
 * <p>POST /api/feedback/{id}/escalate — manager only.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "FeedbackEscalateController", urlPatterns = { "/api/feedback/*" })
public class FeedbackEscalateController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final FeedbackJpaController feedbackDao = JpaFactory.getFeedbackController();
    private final DamageincidentJpaController damageIncidentDao = JpaFactory.getDamageincidentController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            handleEscalate(request, response);
        } catch (RuntimeException exception) {
            handleError(response, "Unable to escalate feedback.", exception);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private void handleEscalate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager");
        if (token == null) return;

        String cleaned = trim(request.getPathInfo());
        if (cleaned.startsWith("/")) cleaned = cleaned.substring(1);
        String[] parts = cleaned.isEmpty() ? new String[0] : cleaned.split("/");
        if (parts.length != 2 || !"escalate".equalsIgnoreCase(parts[1])) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }
        Integer feedbackId = positive(parts[0]);
        if (feedbackId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid feedback ID.");
            return;
        }

        Feedback feedback = feedbackDao.findFeedback(feedbackId);
        if (feedback == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Feedback not found.");
            return;
        }

        Staff staff = resolveStaff(token);
        Integer staffId = staff != null ? staff.getStaffId() : null;
        if (staffId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Unable to resolve the staff account for escalation.");
            return;
        }

        String body = readBody(request);
        String severity = trim(value(request, body, "severity")).toLowerCase(Locale.ROOT);
        if (severity.isEmpty()) severity = "low";
        BigDecimal estimatedCost = decimal(value(request, body, "estimatedCost"));
        String description = trim(value(request, body, "description"));
        if (description.isEmpty()) description = feedback.getContent();

        Damageincident incident = new Damageincident();
        incident.setBookingId(null);
        incident.setTicketId(null);
        incident.setStaffId(staffId);
        incident.setDamageType("infrastructure");
        incident.setSourceType("feedback");
        incident.setSourceId(feedbackId);
        incident.setCustomerName(feedback.getCustomerName());
        incident.setIncidentDescription(description);
        incident.setDamageSeverity(severity);
        incident.setEstimatedCost(estimatedCost != null ? estimatedCost : BigDecimal.ZERO);
        incident.setStatus("open");

        Integer incidentId = damageIncidentDao.createIncident(incident);
        feedbackDao.updateFeedbackStatus(feedbackId, "escalated",
                "Escalated to damage incident #" + incidentId, null, staff);
        recordEscalationAudit(token, feedbackId, incidentId);

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"damageIncidentId\":" + incidentId + "}");
    }

    private Staff resolveStaff(String token) {
        String staffIdStr = sessionDao.getStaffIdByToken(token);
        if (staffIdStr == null || staffIdStr.isEmpty()) return null;
        try {
            return JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
        } catch (Exception ignored) {
            return null;
        }
    }

    private void recordEscalationAudit(String token, Integer feedbackId, Integer incidentId) {
        try {
            Integer staffId = null;
            String staffIdStr = sessionDao.getStaffIdByToken(token);
            if (staffIdStr != null && !staffIdStr.isEmpty()) {
                staffId = Integer.valueOf(staffIdStr);
            }
            auditLogDao.record(staffId, "FEEDBACK_ESCALATED", "Feedback",
                    String.valueOf(feedbackId), "damageIncidentId=" + incidentId);
        } catch (RuntimeException exception) {
            log("Feedback escalated but audit logging failed", exception);
        }
    }

    /* ── Internal utilities ─────────────────────── */

    private String value(HttpServletRequest request, String body, String name) {
        String formValue = request.getParameter(name);
        return trim(formValue).isEmpty() ? trim(extractJsonValue(body, name)) : formValue.trim();
    }

    private String readBody(HttpServletRequest request) {
        try {
            StringBuilder body = new StringBuilder();
            char[] buffer = new char[1024];
            int read;
            while ((read = request.getReader().read(buffer)) != -1) {
                body.append(buffer, 0, read);
            }
            return body.toString();
        } catch (Exception exception) {
            return "";
        }
    }

    private BigDecimal decimal(String value) {
        try {
            return trim(value).isEmpty() ? null : new BigDecimal(trim(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String extractJsonValue(String json, String key) {
        if (json == null || json.isEmpty()) return null;
        int keyIndex = json.indexOf('"' + key + '"');
        int colonIndex = keyIndex < 0 ? -1 : json.indexOf(':', keyIndex);
        if (colonIndex < 0) return null;
        int start = colonIndex + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        if (start >= json.length()) return null;
        if (json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            return end < 0 ? null : json.substring(start + 1, end);
        }
        int end = start;
        while (end < json.length() && ",}".indexOf(json.charAt(end)) < 0) end++;
        return json.substring(start, end).trim();
    }

    private Integer positive(String value) {
        try { int id = Integer.parseInt(value); return id > 0 ? id : null; }
        catch (NumberFormatException e) { return null; }
    }

    private String trim(String value) { return value == null ? "" : value.trim(); }

    private String escape(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escape(message) + "\"}");
    }

    private void handleError(HttpServletResponse response, String message, RuntimeException exception) throws IOException {
        log(message, exception);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
    }
}
