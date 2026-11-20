package controller.issue;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.CustomerIssueJpaController;
import dto.Customerissue;
import dto.Staff;
import utils.AuthUtils;
import utils.GmailNotifier;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Staff issue-action API.
 *
 * <p>POST /api/v1/staff/issues/action/{id} — performs a terminal workflow
 * action on an issue:
 * <ul>
 *   <li>{@code relocate} — marks the issue resolved and records the relocation
 *       action. Only allowed for {@code occupied_slot} / {@code slot_maintenance}
 *       issues that have a linked booking.</li>
 *   <li>{@code checkout} — marks the issue resolved and records the check-out
 *       action. Only allowed for {@code cannot_checkout} / {@code lost_ticket}
 *       issues that have a linked booking.</li>
 *   <li>{@code reject} — marks the issue rejected. Allowed for any issue.</li>
 * </ul>
 * Roles: manager, staff, attendant.</p>
 */
@WebServlet(name = "StaffIssueActionController", urlPatterns = { "/api/v1/staff/issues/action/*" })
public class StaffIssueActionController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected String getAllowedMethods() {
        return "POST, OPTIONS";
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        try {
            handleAction(request, response);
        } catch (RuntimeException exception) {
            log("Unable to process issue action.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue action.");
        }
    }

    private void handleAction(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao,
                "manager", "staff", "attendant");
        if (token == null) return;

        Integer issueId = CustomerIssueSupport.parseId(request.getPathInfo());
        if (issueId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
            return;
        }

        String body = CustomerIssueSupport.readBody(request);
        String action = CustomerIssueSupport.lower(CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "action")));
        if (!"relocate".equals(action) && !"checkout".equals(action) && !"reject".equals(action)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Action must be relocate, checkout or reject.");
            return;
        }
        String staffResponse = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "staffResponse"));
        String staffNote = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "staffNote"));

        Customerissue issue = issueDao.findIssue(issueId);
        if (issue == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        String issueType = CustomerIssueSupport.lower(issue.getIssueType());
        boolean linkedBooking = issue.getBooking() != null;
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

        String status = "reject".equals(action) ? "rejected" : "resolved";

        Staff handledBy = CustomerIssueSupport.resolveStaff(sessionDao, token);
        Customerissue updated = issueDao.applyAction(issueId, status, action,
                CustomerIssueSupport.emptyToNull(staffResponse),
                CustomerIssueSupport.emptyToNull(staffNote), handledBy);
        if (updated == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        Integer staffId = handledBy != null ? handledBy.getStaffId() : null;
        try {
            auditLogDao.record(staffId, "CUSTOMER_ISSUE_ACTION", "CustomerIssue",
                    String.valueOf(issueId), "action=" + action + ",status=" + status);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }

        // Send the response email asynchronously so the staff UI isn't blocked
        // by SMTP delivery (same pattern as the issue-update flow).
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    GmailNotifier.sendIssueResponse(updated, status);
                } catch (Exception ignored) {
                    java.util.logging.Logger.getLogger(StaffIssueActionController.class.getName())
                            .log(java.util.logging.Level.SEVERE,
                                    "Failed to send issue response email for #" + issueId, ignored);
                }
            }
        }, "issue-action-email-" + issueId).start();

        JsonResponse.ok(response, "status", status, "staffAction", action);
    }
}
