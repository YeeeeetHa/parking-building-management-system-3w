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
 * Staff issue-update API.
 *
 * <p>PUT /api/v1/staff/issues/update/{id} — updates status / reply / note.
 * Roles: manager, staff, attendant.</p>
 */
@WebServlet(name = "StaffIssueUpdateController", urlPatterns = { "/api/v1/staff/issues/update/*" })
public class StaffIssueUpdateController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected String getAllowedMethods() {
        return "PUT, OPTIONS";
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        try {
            handleUpdate(request, response);
        } catch (RuntimeException exception) {
            log("Unable to update issue.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to update issue.");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao,
                "manager", "staff", "attendant");
        if (token == null) return;

        Integer issueId = CustomerIssueSupport.parseId(request.getPathInfo());
        if (issueId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
            return;
        }

        String body = CustomerIssueSupport.readBody(request);
        String status = CustomerIssueSupport.lower(CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "status")));
        String staffResponse = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "staffResponse"));
        String staffNote = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "staffNote"));
        if (status.isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "A status is required.");
            return;
        }
        if (!CustomerIssueSupport.isAllowedStatus(status)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid status.");
            return;
        }

        Staff handledBy = CustomerIssueSupport.resolveStaff(sessionDao, token);
        Customerissue updated = issueDao.updateIssue(issueId, status,
                CustomerIssueSupport.emptyToNull(staffResponse),
                CustomerIssueSupport.emptyToNull(staffNote), handledBy);
        if (updated == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        Integer staffId = handledBy != null ? handledBy.getStaffId() : null;
        try {
            auditLogDao.record(staffId, "CUSTOMER_ISSUE_UPDATED", "CustomerIssue",
                    String.valueOf(issueId), "status=" + status);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }

        // Send the response email asynchronously so the staff UI isn't blocked
        // by SMTP delivery (same pattern as the booking confirmation flow).
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    GmailNotifier.sendIssueResponse(updated, status);
                } catch (Exception ignored) {
                    java.util.logging.Logger.getLogger(StaffIssueUpdateController.class.getName())
                            .log(java.util.logging.Level.SEVERE,
                                    "Failed to send issue response email for #" + issueId, ignored);
                }
            }
        }, "issue-response-email-" + issueId).start();

        JsonResponse.ok(response);
    }
}
