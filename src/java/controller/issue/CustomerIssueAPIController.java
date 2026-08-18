package controller.issue;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.CustomerIssueJpaController;
import dao.CustomerJpaController;
import dao.DamageincidentJpaController;
import dao.MonthlyPassJpaController;
import dao.BookingJpaController;
import utils.CustomerSessionManager;
import utils.SessionManager;
import dto.Booking;
import dto.Customer;
import dto.Customerissue;
import dto.Damageincident;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Ticket;

import utils.AuthUtils;
import utils.GmailNotifier;
import utils.JpaFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Customer "Report Issue" workflow.
 *
 * <p>Customer endpoints (auth: customer token):
 * <ul>
 *   <li>GET  /api/v1/customer/issues      — own issues, newest first</li>
 *   <li>POST /api/v1/customer/issues      — create an issue anchored to a booking/pass</li>
 *   <li>GET  /api/v1/customer/issues/{id} — one issue</li>
 * </ul></p>
 *
 * <p>Staff endpoints (auth: staff token):
 * <ul>
 *   <li>GET  /api/v1/staff/issues              — issue queue with embedded session</li>
 *   <li>PUT  /api/v1/staff/issues/{id}         — update status / reply / note</li>
 *   <li>POST /api/v1/staff/issues/{id}/resolve — mark resolved</li>
 *   <li>POST /api/v1/staff/issues/{id}/close   — close</li>
 *   <li>POST /api/v1/staff/issues/{id}/escalate — escalate to a Damage_incident</li>
 * </ul></p>
 */
@WebServlet(name = "CustomerIssueAPIController", urlPatterns = {
        "/api/v1/customer/issues", "/api/v1/customer/issues/*",
        "/api/v1/staff/issues", "/api/v1/staff/issues/*" })
public class CustomerIssueAPIController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";

    /** Allowed operational issue types (value → default priority). */
    private static final String[] ISSUE_TYPES = {
        "forgot_slot", "lost_ticket", "vehicle_damage", "wrong_fee",
        "occupied_slot", "facility_problem", "other"
    };

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final MonthlyPassJpaController monthlyPassDao = JpaFactory.getMonthlyPassController();
    private final DamageincidentJpaController damageIncidentDao = JpaFactory.getDamageincidentController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());
    private final CustomerSessionManager customerSessionDao = CustomerSessionManager.getInstance();

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    /* ── GET ─────────────────────────────────────────── */

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String servletPath = request.getServletPath();
            if (servletPath != null && servletPath.startsWith("/api/v1/customer/issues")) {
                handleCustomerGet(request, response);
            } else if (servletPath != null && servletPath.startsWith("/api/v1/staff/issues")) {
                handleStaffGet(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to load issues.", exception);
        }
    }

    private void handleCustomerGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
            return;
        }
        String pathInfo = request.getPathInfo();
        if (pathInfo == null || "/".equals(pathInfo) || pathInfo.isEmpty()) {
            List<Customerissue> issues = issueDao.findIssuesByCustomerId(customerId);
            StringBuilder json = new StringBuilder("{\"success\":true,\"issues\":[");
            for (int i = 0; i < issues.size(); i++) {
                if (i > 0) json.append(',');
                appendIssueJson(json, issues.get(i), null);
            }
            json.append("]}");
            response.getWriter().write(json.toString());
            return;
        }
        Integer issueId = parseId(pathInfo);
        if (issueId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
            return;
        }
        Customerissue issue = issueDao.findIssue(issueId);
        if (issue == null || issue.getCustomer() == null
                || !customerId.equals(issue.getCustomer().getCustomerId())) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }
        StringBuilder json = new StringBuilder("{\"success\":true,\"issue\":");
        appendIssueJson(json, issue, null);
        json.append('}');
        response.getWriter().write(json.toString());
    }

    private void handleStaffGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = requireOps(request, response);
        if (token == null) return;

        String statusFilter = lower(trim(request.getParameter("status")));
        String typeFilter = lower(trim(request.getParameter("type")));
        String priorityFilter = lower(trim(request.getParameter("priority")));
        String q = lower(trim(request.getParameter("q")));

        List<Customerissue> issues = issueDao.findAllIssues();
        StringBuilder json = new StringBuilder("{\"success\":true,\"items\":[");
        int count = 0;
        for (Customerissue issue : issues) {
            if (!statusFilter.isEmpty() && !"all".equals(statusFilter)
                    && !statusFilter.equals(lower(issue.getStatus()))) continue;
            if (!typeFilter.isEmpty() && !"all".equals(typeFilter)
                    && !typeFilter.equals(lower(issue.getIssueType()))) continue;
            if (!priorityFilter.isEmpty() && !"all".equals(priorityFilter)
                    && !priorityFilter.equals(lower(issue.getPriority()))) continue;
            if (!q.isEmpty() && !matchesQuery(issue, q)) continue;
            if (count > 0) json.append(',');
            appendStaffIssueJson(json, issue);
            count++;
        }
        json.append("]}");
        response.getWriter().write(json.toString());
    }

    /* ── POST ────────────────────────────────────────── */

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String servletPath = request.getServletPath();
            if (servletPath != null && servletPath.startsWith("/api/v1/customer/issues")) {
                handleCustomerCreate(request, response);
            } else if (servletPath != null && servletPath.startsWith("/api/v1/staff/issues")) {
                handleStaffAction(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process issue request.", exception);
        }
    }

    private void handleCustomerCreate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
            return;
        }
        Customer customer = customerDao.findCustomer(customerId);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String body = readBody(request);
        Integer bookingId = positiveInteger(value(request, body, "bookingId"));
        Integer passId = positiveInteger(value(request, body, "passId"));
        String issueType = trim(value(request, body, "issueType"));
        String description = trim(value(request, body, "description"));

        if (!isAllowedIssueType(issueType)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "A valid issue type is required.");
            return;
        }
        if (description.isEmpty() || description.length() > 1000) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A description between 1 and 1000 characters is required.");
            return;
        }
        if (bookingId == null && passId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "An issue must be linked to a booking or a monthly pass.");
            return;
        }

        Customerissue issue = new Customerissue();
        issue.setCustomer(customer);
        issue.setIssueType(issueType);
        issue.setDescription(description);
        issue.setPriority(computePriority(issueType, description));

        if (bookingId != null) {
            Booking booking = bookingDao.findBookingDetails(bookingId);
            if (booking == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking not found.");
                return;
            }
            boolean owns = booking.getCustomer() != null
                    && customerId.equals(booking.getCustomer().getCustomerId());
            if (!owns) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "This booking does not belong to the signed-in account.");
                return;
            }
            issue.setBooking(booking);
            Ticket ticket = issueDao.findLatestTicketByBookingId(bookingId);
            if (ticket != null) issue.setTicket(ticket);
        }
        if (passId != null) {
            MonthlyPass pass = monthlyPassDao.findMonthlyPass(passId);
            if (pass == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Monthly pass not found.");
                return;
            }
            boolean owns = pass.getCustomer() != null
                    && customerId.equals(pass.getCustomer().getCustomerId());
            if (!owns) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "This monthly pass does not belong to the signed-in account.");
                return;
            }
            issue.setPass(pass);
        }

        Integer issueId = issueDao.createIssue(issue);
        recordAudit(null, "CUSTOMER_ISSUE_CREATED", issueId, "type=" + issueType);

        // Best-effort confirmation email
        try {
            GmailNotifier.sendIssueConfirmation(customer, issueId, issueType);
        } catch (Exception ignored) {
            log("Failed to send issue confirmation email for #" + issueId);
        }

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"customerIssueId\":" + issueId + "}");
    }

    private void handleStaffAction(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String pathInfo = request.getPathInfo();
        String[] parts = actionParts(pathInfo);
        if (parts == null || parts.length != 2) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid action path.");
            return;
        }
        Integer issueId = positiveInteger(parts[0]);
        String action = parts[1].toLowerCase(Locale.ROOT);
        if (issueId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
            return;
        }

        // Escalation is manager/staff only — attendants are excluded.
        boolean escalate = "escalate".equals(action);
        String token = escalate ? requireManagerStaff(request, response) : requireOps(request, response);
        if (token == null) return;

        String body = readBody(request);
        Customerissue issue = issueDao.findIssue(issueId);
        if (issue == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }
        dto.Staff handledBy = resolveStaff(token);

        if (escalate) {
            handleEscalate(request, response, body, issue, handledBy);
            return;
        }

        String staffResponse = trim(value(request, body, "staffResponse"));
        String staffNote = trim(value(request, body, "staffNote"));
        String status;
        switch (action) {
            case "resolve": status = "resolved"; break;
            case "close":   status = "closed";   break;
            default:
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Unsupported action.");
                return;
        }

        Customerissue updated = issueDao.updateIssue(issueId, status,
                emptyToNull(staffResponse), emptyToNull(staffNote), handledBy);
        if (updated == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }
        recordAudit(staffId(handledBy), "CUSTOMER_ISSUE_" + action.toUpperCase(Locale.ROOT),
                issueId, "status=" + status);

        // Best-effort customer notification
        try {
            GmailNotifier.sendIssueResponse(updated, status);
        } catch (Exception ignored) {
            log("Failed to send issue response email for #" + issueId);
        }

        response.getWriter().write("{\"success\":true}");
    }

    private void handleEscalate(HttpServletRequest request, HttpServletResponse response, String body,
            Customerissue issue, dto.Staff staff) throws IOException {
        Integer bookingId = issue.getBooking() != null ? issue.getBooking().getBookingId() : null;
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Only booking-anchored issues can be escalated to a damage incident.");
            return;
        }
        Integer staffId = staff != null ? staff.getStaffId() : null;
        if (staffId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Unable to resolve the staff account for escalation.");
            return;
        }
        BigDecimal estimatedCost = decimal(value(request, body, "estimatedCost"));
        String severity = trim(value(request, body, "severity"));
        if (severity.isEmpty()) severity = "medium";
        String description = trim(value(request, body, "description"));
        if (description.isEmpty()) description = issue.getDescription();

        Damageincident incident = new Damageincident();
        incident.setBookingId(bookingId);
        incident.setTicketId(issue.getTicket() != null ? issue.getTicket().getTicketId() : null);
        incident.setStaffId(staffId);
        Customer customer = issue.getCustomer();
        if (customer != null) {
            incident.setCustomerName(customer.getName());
            incident.setCustomerPhone(customer.getPhone());
        }
        if (issue.getBooking() != null) {
            incident.setLicensePlate(issue.getBooking().getLicensePlate());
        }
        incident.setIncidentDescription(description);
        incident.setDamageSeverity(severity);
        incident.setEstimatedCost(estimatedCost != null ? estimatedCost : BigDecimal.ZERO);
        incident.setStatus("submitted");

        Integer incidentId = damageIncidentDao.createIncident(incident);
        issueDao.updateIssue(issue.getCustomerIssueId(), "escalated", null,
                "Escalated to damage incident #" + incidentId, staff);
        recordAudit(staffId, "CUSTOMER_ISSUE_ESCALATED", issue.getCustomerIssueId(),
                "damageIncidentId=" + incidentId);

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"damageIncidentId\":" + incidentId + "}");
    }

    /* ── PUT ─────────────────────────────────────────── */

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String servletPath = request.getServletPath();
            if (servletPath == null || !servletPath.startsWith("/api/v1/staff/issues")) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            String token = requireOps(request, response);
            if (token == null) return;

            String[] parts = actionParts(request.getPathInfo());
            if (parts == null || parts.length != 1) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
                return;
            }
            Integer issueId = positiveInteger(parts[0]);
            if (issueId == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
                return;
            }

            String body = readBody(request);
            String status = lower(trim(value(request, body, "status")));
            String staffResponse = trim(value(request, body, "staffResponse"));
            String staffNote = trim(value(request, body, "staffNote"));
            if (status.isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "A status is required.");
                return;
            }
            if (!isAllowedStatus(status)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid status.");
                return;
            }

            dto.Staff handledBy = resolveStaff(token);
            Customerissue updated = issueDao.updateIssue(issueId, status,
                    emptyToNull(staffResponse), emptyToNull(staffNote), handledBy);
            if (updated == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
                return;
            }
            recordAudit(staffId(handledBy), "CUSTOMER_ISSUE_UPDATED", issueId, "status=" + status);

            try {
                GmailNotifier.sendIssueResponse(updated, status);
            } catch (Exception ignored) {
                log("Failed to send issue response email for #" + issueId);
            }

            response.getWriter().write("{\"success\":true}");
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to update issue.", exception);
        }
    }

    /* ── JSON serialization ─────────────────────────── */

    private void appendIssueJson(StringBuilder json, Customerissue issue, String sessionJson) {
        json.append('{');
        json.append("\"customerIssueId\":").append(n(issue.getCustomerIssueId())).append(',');
        json.append("\"issueType\":\"").append(escape(issue.getIssueType())).append("\",");
        json.append("\"description\":\"").append(escape(issue.getDescription())).append("\",");
        json.append("\"status\":\"").append(escape(issue.getStatus())).append("\",");
        json.append("\"priority\":\"").append(escape(issue.getPriority())).append("\",");
        json.append("\"staffResponse\":\"").append(escape(issue.getStaffResponse())).append("\",");
        json.append("\"staffNote\":\"").append(escape(issue.getStaffNote())).append("\",");
        json.append("\"bookingId\":").append(issue.getBooking() != null ? issue.getBooking().getBookingId() : null).append(',');
        json.append("\"passId\":").append(issue.getPass() != null ? issue.getPass().getPassId() : null).append(',');
        json.append("\"ticketId\":").append(issue.getTicket() != null ? issue.getTicket().getTicketId() : null).append(',');
        json.append("\"licensePlate\":\"").append(escape(issuePlate(issue))).append("\",");
        json.append("\"customerName\":\"").append(escape(issue.getCustomer() != null ? issue.getCustomer().getName() : "")).append("\",");
        json.append("\"createdAt\":\"").append(formatDate(issue.getCreatedAt())).append("\",");
        json.append("\"updatedAt\":\"").append(formatDate(issue.getUpdatedAt())).append("\",");
        json.append("\"resolvedAt\":\"").append(formatDate(issue.getResolvedAt())).append("\"");
        if (sessionJson != null) {
            json.append(",\"session\":").append(sessionJson);
        }
        json.append('}');
    }

    private void appendStaffIssueJson(StringBuilder json, Customerissue issue) {
        appendIssueJson(json, issue, buildSessionJson(issue));
    }

    private String buildSessionJson(Customerissue issue) {
        StringBuilder session = new StringBuilder("{");
        Integer bookingId = issue.getBooking() != null ? issue.getBooking().getBookingId() : null;
        if (bookingId != null) {
            Booking booking = issue.getBooking();
            Ticket ticket = issue.getTicket() != null ? issue.getTicket()
                    : issueDao.findLatestTicketByBookingId(bookingId);
            session.append("\"bookingId\":").append(bookingId).append(',');
            session.append("\"ticketId\":").append(ticket != null ? ticket.getTicketId() : null).append(',');
            session.append("\"licensePlate\":\"").append(escape(booking.getLicensePlate())).append("\",");
            Parkingslot slot = booking.getSlotId();
            session.append("\"slotCode\":\"").append(escape(slot == null ? "" : slot.getSlotCode())).append("\",");
            session.append("\"areaCode\":\"").append(escape(slot == null || slot.getAreaId() == null ? "" : slot.getAreaId().getAreaCode())).append("\",");
            session.append("\"status\":\"").append(escape(booking.getStatus())).append("\",");
            session.append("\"paymentMethod\":\"").append(escape(booking.getPaymentMethod())).append("\",");
            session.append("\"entryTime\":\"").append(formatDate(ticket != null ? ticket.getEntryTime() : null)).append("\",");
            session.append("\"expectedCheckOutAt\":\"").append(formatDate(ticket != null ? ticket.getExpectedCheckOutAt() : null)).append("\"");
        } else if (issue.getPass() != null) {
            MonthlyPass pass = issue.getPass();
            session.append("\"passId\":").append(pass.getPassId()).append(',');
            session.append("\"licensePlate\":\"").append(escape(pass.getLicensePlate())).append("\",");
            session.append("\"status\":\"").append(escape(pass.getStatus())).append("\",");
            session.append("\"startDate\":\"").append(formatDate(pass.getStartDate())).append("\",");
            session.append("\"endDate\":\"").append(formatDate(pass.getEndDate())).append("\"");
        }
        session.append('}');
        return session.toString();
    }

    private String issuePlate(Customerissue issue) {
        if (issue.getBooking() != null && issue.getBooking().getLicensePlate() != null) {
            return issue.getBooking().getLicensePlate();
        }
        if (issue.getPass() != null && issue.getPass().getLicensePlate() != null) {
            return issue.getPass().getLicensePlate();
        }
        return "";
    }

    /* ── Priority computation ───────────────────────── */

    private String computePriority(String issueType, String description) {
        String typeLower = lower(issueType);
        String contentLower = lower(description);
        String combined = typeLower + " " + contentLower;
        if (matchesAny(combined, "fire", "explosion", "accident", "injured", "bleeding",
                "emergency", "collision", "death", "trapped")) {
            return "critical";
        }
        switch (typeLower) {
            case "vehicle_damage": return "critical";
            case "forgot_slot":
            case "lost_ticket":
            case "occupied_slot":   return "high";
            case "wrong_fee":
            case "facility_problem": return "medium";
            default:                 return "low";
        }
    }

    private boolean matchesAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    /* ── Authorization ──────────────────────────────── */

    private String requireOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff", "attendant");
    }

    private String requireManagerStaff(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
    }

    /* ── Resolution helpers ─────────────────────────── */

    private Integer resolveCustomerId(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                Integer customerId = customerSessionDao.getCustomerIdByToken(token);
                if (customerId != null) return customerId;
            }
        }
        String cookie = readCookie(request, "SP_CUST_AUTH");
        if (cookie != null && !cookie.isEmpty()) {
            Integer customerId = customerSessionDao.getCustomerIdByToken(cookie);
            if (customerId != null) return customerId;
        }
        return null;
    }

    private String readCookie(HttpServletRequest request, String name) {
        javax.servlet.http.Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (javax.servlet.http.Cookie cookie : cookies) {
                if (name.equals(cookie.getName())) return cookie.getValue();
            }
        }
        return null;
    }

    private dto.Staff resolveStaff(String token) {
        String staffIdStr = sessionDao.getStaffIdByToken(token);
        if (staffIdStr == null || staffIdStr.isEmpty()) return null;
        try {
            return JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
        } catch (Exception ignored) {
            return null;
        }
    }

    private Integer staffId(dto.Staff staff) {
        return staff != null ? staff.getStaffId() : null;
    }

    private void recordAudit(Integer staffId, String action, Integer issueId, String detail) {
        try {
            auditLogDao.record(staffId, action, "CustomerIssue", String.valueOf(issueId), detail);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }
    }

    /* ── Small utilities ────────────────────────────── */

    private boolean isAllowedIssueType(String issueType) {
        for (String allowed : ISSUE_TYPES) {
            if (allowed.equals(lower(issueType))) return true;
        }
        return false;
    }

    private boolean isAllowedStatus(String status) {
        return "open".equals(status) || "in_progress".equals(status)
                || "resolved".equals(status) || "rejected".equals(status)
                || "closed".equals(status) || "escalated".equals(status);
    }

    private boolean matchesQuery(Customerissue issue, String q) {
        if (issue.getDescription() != null && lower(issue.getDescription()).contains(q)) return true;
        if (issue.getCustomer() != null && issue.getCustomer().getName() != null
                && lower(issue.getCustomer().getName()).contains(q)) return true;
        String plate = issuePlate(issue);
        return !plate.isEmpty() && lower(plate).contains(q);
    }

    /** Parses a one-element or two-element path such as "/12" or "/12/resolve". */
    private String[] actionParts(String pathInfo) {
        String cleaned = trim(pathInfo);
        if (cleaned.startsWith("/")) cleaned = cleaned.substring(1);
        if (cleaned.isEmpty()) return new String[0];
        return cleaned.split("/");
    }

    private Integer parseId(String pathInfo) {
        String cleaned = trim(pathInfo);
        if (cleaned.startsWith("/")) cleaned = cleaned.substring(1);
        return cleaned.contains("/") ? null : positiveInteger(cleaned);
    }

    private Integer positiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private BigDecimal decimal(String value) {
        try {
            return trim(value).isEmpty() ? null : new BigDecimal(trim(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String readBody(HttpServletRequest request) {
        try {
            Scanner scanner = new Scanner(request.getInputStream(), "UTF-8");
            try {
                return scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
            } finally {
                scanner.close();
            }
        } catch (Exception exception) {
            return "";
        }
    }

    private String value(HttpServletRequest request, String body, String name) {
        String formValue = request.getParameter(name);
        return trim(formValue).isEmpty() ? trim(extractJsonValue(body, name)) : formValue.trim();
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

    private String formatDate(Date value) {
        return value == null ? "" : new SimpleDateFormat(DATE_PATTERN).format(value);
    }

    private void handleServerError(HttpServletResponse response, String message, RuntimeException exception)
            throws IOException {
        log(message, exception);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private String emptyToNull(String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String escape(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    private String n(Integer value) {
        return value == null ? "null" : String.valueOf(value);
    }
}
