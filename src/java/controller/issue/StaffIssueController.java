package controller.issue;

import dao.StaffJpaController;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.CustomerIssueJpaController;
import dao.IssueAttachmentJpaController;
import dto.Booking;
import dto.Staff;
import dto.SupportCase;
import dto.Ticket;
import utils.AuthUtils;
import utils.GmailNotifier;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Consolidated staff issue queue and workflow operations under {@code /api/v1/issues}.
 *
 * <ul>
 *   <li>{@code GET  /api/v1/issues} — list/filter issues queue (admin, manager, staff, attendant)</li>
 *   <li>{@code PUT  /api/v1/issues/{id}} — update status, staffResponse, and staffNote</li>
 *   <li>{@code POST /api/v1/issues/{id}/resolve} — mark issue resolved</li>
 *   <li>{@code POST /api/v1/issues/{id}/close} — mark issue closed</li>
 *   <li>{@code POST /api/v1/issues/{id}/actions} — perform operational action (relocate | checkout | reject)</li>
 * </ul>
 */
@WebServlet(name = "StaffIssueController", urlPatterns = { "/api/v1/issues", "/api/v1/issues/*" })
public class StaffIssueController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.get(CustomerIssueJpaController.class);
    private final IssueAttachmentJpaController issueAttachmentDao = JpaFactory.get(IssueAttachmentJpaController.class);
    private final AuditlogJpaController auditLogDao = JpaFactory.get(AuditlogJpaController.class);
    private final SessionManager sessionDao = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        try {
            if (pathSegments(request).length != 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            String token = AuthUtils.requireRole(request, response, sessionDao,
                    "admin", "manager", "staff", "attendant");
            if (token == null) return;

            String statusFilter = CustomerIssueSupport.lower(CustomerIssueSupport.trim(request.getParameter("status")));
            String typeFilter = CustomerIssueSupport.lower(CustomerIssueSupport.trim(request.getParameter("type")));
            String priorityFilter = CustomerIssueSupport.lower(CustomerIssueSupport.trim(request.getParameter("priority")));
            String q = CustomerIssueSupport.lower(CustomerIssueSupport.trim(request.getParameter("q")));

            String contextPath = request.getContextPath();
            List<SupportCase> issues = issueDao.findAllIssues();
            List<Object> items = new ArrayList<>();
            for (SupportCase issue : issues) {
                if (!statusFilter.isEmpty() && !"all".equals(statusFilter)
                        && !statusFilter.equals(CustomerIssueSupport.lower(issue.getStatus()))) continue;
                if (!typeFilter.isEmpty() && !"all".equals(typeFilter)
                        && !typeFilter.equals(CustomerIssueSupport.lower(issue.getCaseType()))) continue;
                if (!priorityFilter.isEmpty() && !"all".equals(priorityFilter)
                        && !priorityFilter.equals(CustomerIssueSupport.lower(issue.getPriority()))) continue;
                if (!q.isEmpty() && !CustomerIssueSupport.matchesQuery(issue, q)) continue;
                Booking booking = CustomerIssueSupport.resolveBooking(issue);
                Ticket latestTicket = issue.getTicket() != null ? issue.getTicket()
                        : (booking != null ? issueDao.findLatestTicketByBookingId(booking.getBookingId()) : null);
                items.add(CustomerIssueSupport.issueMap(
                        issue, CustomerIssueSupport.sessionMap(issue, latestTicket),
                        issueAttachmentDao.findByIssueId(issue.getCaseId()), contextPath));
            }
            JsonResponse.ok(response, "items", items);
        } catch (RuntimeException exception) {
            log("Unable to load issues.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load issues.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String token = AuthUtils.requireRole(request, response, sessionDao,
                    "admin", "manager", "staff", "attendant");
            if (token == null) return;

            String[] segs = pathSegments(request);
            if (segs.length != 1) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
                return;
            }
            Integer issueId = CustomerIssueSupport.parseId(segs[0]);
            if (issueId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
                return;
            }

            String rawBody = readBody(request);
            JsonObject json = parseJsonObject(rawBody);
            Map<String, String> form = parseFormBody(rawBody);

            String status = CustomerIssueSupport.lower(CustomerIssueSupport.trim(
                    extractParam(request, json, form, "status")));
            String staffResponse = CustomerIssueSupport.trim(extractParam(request, json, form, "staffResponse"));
            String staffNote = CustomerIssueSupport.trim(extractParam(request, json, form, "staffNote"));

            if (status.isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "A status is required.");
                return;
            }
            if (!CustomerIssueSupport.isAllowedStatus(status)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid status.");
                return;
            }

            Staff handledBy = CustomerIssueSupport.resolveStaff(sessionDao, token);
            String normalizedStatus = status.toUpperCase();
            SupportCase updated = issueDao.updateIssue(issueId, normalizedStatus,
                    CustomerIssueSupport.emptyToNull(staffResponse),
                    CustomerIssueSupport.emptyToNull(staffNote), handledBy);
            if (updated == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
                return;
            }

            recordIssueAudit(handledBy, "CUSTOMER_ISSUE_UPDATED", issueId, "status=" + normalizedStatus);
            sendIssueEmailAsync(updated, normalizedStatus, "issue-response-email-" + issueId);
            JsonResponse.ok(response);
        } catch (RuntimeException exception) {
            log("Unable to update issue.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to update issue.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String token = AuthUtils.requireRole(request, response, sessionDao,
                    "admin", "manager", "staff", "attendant");
            if (token == null) return;

            String[] segs = pathSegments(request);
            if (segs.length != 2) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            Integer issueId = CustomerIssueSupport.parseId(segs[0]);
            if (issueId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
                return;
            }

            String endpointAction = segs[1];
            if ("resolve".equals(endpointAction)) {
                handleTerminalStatus(request, response, token, issueId, "RESOLVED", "CUSTOMER_ISSUE_RESOLVED");
            } else if ("close".equals(endpointAction)) {
                handleTerminalStatus(request, response, token, issueId, "CLOSED", "CUSTOMER_ISSUE_CLOSED");
            } else if ("actions".equals(endpointAction)) {
                handleOperationalAction(request, response, token, issueId);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            log("Unable to process issue request.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue request.");
        }
    }

    private void handleTerminalStatus(HttpServletRequest request, HttpServletResponse response, String token,
            Integer issueId, String targetStatus, String auditAction) throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String staffResponse = CustomerIssueSupport.trim(extractParam(request, json, form, "staffResponse"));
        String staffNote = CustomerIssueSupport.trim(extractParam(request, json, form, "staffNote"));

        Staff handledBy = CustomerIssueSupport.resolveStaff(sessionDao, token);
        SupportCase updated = issueDao.updateIssue(issueId, targetStatus,
                CustomerIssueSupport.emptyToNull(staffResponse),
                CustomerIssueSupport.emptyToNull(staffNote), handledBy);
        if (updated == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        recordIssueAudit(handledBy, auditAction, issueId, "status=" + targetStatus);
        try {
            GmailNotifier.sendIssueResponse(updated, targetStatus);
        } catch (Exception ignored) {
            log("Failed to send issue response email for #" + issueId);
        }
        JsonResponse.ok(response);
    }

    private void handleOperationalAction(HttpServletRequest request, HttpServletResponse response, String token,
            Integer issueId) throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String action = CustomerIssueSupport.lower(CustomerIssueSupport.trim(
                extractParam(request, json, form, "action")));
        if (!"relocate".equals(action) && !"checkout".equals(action) && !"reject".equals(action)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Action must be relocate, checkout or reject.");
            return;
        }
        String staffResponse = CustomerIssueSupport.trim(extractParam(request, json, form, "staffResponse"));
        String staffNote = CustomerIssueSupport.trim(extractParam(request, json, form, "staffNote"));

        SupportCase issue = issueDao.findIssue(issueId);
        if (issue == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        String issueType = CustomerIssueSupport.lower(issue.getCaseType());
        boolean linkedBooking = CustomerIssueSupport.resolveBooking(issue) != null;
        if ("relocate".equals(action)
                && !"occupied_slot".equals(issueType) && !"slot_maintenance".equals(issueType)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Relocate is only available for occupied-slot or slot-maintenance issues.");
            return;
        }
        if ("checkout".equals(action)
                && !"cannot_checkout".equals(issueType) && !"lost_ticket".equals(issueType)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Check-out is only available for cannot-checkout or lost-ticket issues.");
            return;
        }
        if (("relocate".equals(action) || "checkout".equals(action)) && !linkedBooking) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "This issue has no linked booking to act on.");
            return;
        }

        String status = "reject".equals(action) ? "REJECTED" : "RESOLVED";
        Staff handledBy = CustomerIssueSupport.resolveStaff(sessionDao, token);
        SupportCase updated = issueDao.applyAction(issueId, status, action.toUpperCase(),
                CustomerIssueSupport.emptyToNull(staffResponse),
                CustomerIssueSupport.emptyToNull(staffNote), handledBy);
        if (updated == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        recordIssueAudit(handledBy, "CUSTOMER_ISSUE_ACTION", issueId, "action=" + action + ",status=" + status);
        sendIssueEmailAsync(updated, status, "issue-action-email-" + issueId);
        JsonResponse.ok(response, "status", status, "staffAction", action);
    }

    private void recordIssueAudit(Staff handledBy, String auditAction, Integer issueId, String detail) {
        Integer staffId = handledBy != null ? handledBy.getStaffId() : null;
        try {
            auditLogDao.record(staffId, auditAction, "CustomerIssue", String.valueOf(issueId), detail);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }
    }

    private void sendIssueEmailAsync(SupportCase updated, String status, String threadName) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    GmailNotifier.sendIssueResponse(updated, status);
                } catch (Exception ignored) {
                    log("Failed to send issue response email");
                }
            }
        }, threadName).start();
    }
}
