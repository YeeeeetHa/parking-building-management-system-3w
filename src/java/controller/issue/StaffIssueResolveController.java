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
 * Staff issue-resolve API.
 *
 * <p>POST /api/v1/staff/issues/resolve/{id} — marks an issue resolved.
 * Roles: manager, staff, attendant.</p>
 */
@WebServlet(name = "StaffIssueResolveController", urlPatterns = { "/api/v1/staff/issues/resolve/*" })
public class StaffIssueResolveController extends BaseHttpServlet {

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
            handleResolve(request, response);
        } catch (RuntimeException exception) {
            log("Unable to process issue request.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue request.");
        }
    }

    private void handleResolve(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao,
                "manager", "staff", "attendant");
        if (token == null) return;

        Integer issueId = CustomerIssueSupport.parseId(request.getPathInfo());
        if (issueId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
            return;
        }

        String body = CustomerIssueSupport.readBody(request);
        String staffResponse = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "staffResponse"));
        String staffNote = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "staffNote"));

        Staff handledBy = CustomerIssueSupport.resolveStaff(sessionDao, token);
        Customerissue updated = issueDao.updateIssue(issueId, "resolved",
                CustomerIssueSupport.emptyToNull(staffResponse),
                CustomerIssueSupport.emptyToNull(staffNote), handledBy);
        if (updated == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        Integer staffId = handledBy != null ? handledBy.getStaffId() : null;
        try {
            auditLogDao.record(staffId, "CUSTOMER_ISSUE_RESOLVED", "CustomerIssue",
                    String.valueOf(issueId), "status=resolved");
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }

        try {
            GmailNotifier.sendIssueResponse(updated, "resolved");
        } catch (Exception ignored) {
            log("Failed to send issue response email for #" + issueId);
        }

        JsonResponse.ok(response);
    }
}
