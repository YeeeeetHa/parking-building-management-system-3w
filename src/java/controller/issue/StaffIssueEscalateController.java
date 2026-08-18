package controller.issue;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.CustomerIssueJpaController;
import dao.DamageincidentJpaController;
import dto.Customer;
import dto.Customerissue;
import dto.Damageincident;
import dto.Staff;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

import java.io.IOException;
import java.math.BigDecimal;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Staff issue-escalation API.
 *
 * <p>POST /api/v1/staff/issues/escalate/{id} — escalates an issue to a
 * {@code Damage_incident} and sets the issue status to {@code escalated}.
 * Roles: manager, staff (attendants excluded).</p>
 */
@WebServlet(name = "StaffIssueEscalateController", urlPatterns = { "/api/v1/staff/issues/escalate/*" })
public class StaffIssueEscalateController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final DamageincidentJpaController damageIncidentDao = JpaFactory.getDamageincidentController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected String getAllowedMethods() {
        return "POST, OPTIONS";
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            handleEscalate(request, response);
        } catch (RuntimeException exception) {
            log("Unable to process issue request.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue request.");
        }
    }

    private void handleEscalate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
        if (token == null) return;

        Integer issueId = CustomerIssueSupport.parseId(request.getPathInfo());
        if (issueId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
            return;
        }

        String body = CustomerIssueSupport.readBody(request);
        Customerissue issue = issueDao.findIssue(issueId);
        if (issue == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
            return;
        }

        Integer bookingId = issue.getBooking() != null ? issue.getBooking().getBookingId() : null;
        Integer passId = issue.getPass() != null ? issue.getPass().getPassId() : null;
        if (bookingId == null && passId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Only booking- or pass-anchored issues can be escalated to a damage incident.");
            return;
        }

        Staff staff = CustomerIssueSupport.resolveStaff(sessionDao, token);
        Integer staffId = staff != null ? staff.getStaffId() : null;
        if (staffId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Unable to resolve the staff account for escalation.");
            return;
        }

        BigDecimal estimatedCost = CustomerIssueSupport.decimal(
                CustomerIssueSupport.value(request, body, "estimatedCost"));
        String severity = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "severity"));
        if (severity.isEmpty()) severity = "medium";
        String description = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "description"));
        if (description.isEmpty()) description = issue.getDescription();

        Damageincident incident = new Damageincident();
        incident.setBookingId(bookingId);
        incident.setTicketId(issue.getTicket() != null ? issue.getTicket().getTicketId() : null);
        incident.setStaffId(staffId);
        incident.setDamageType("vehicle");
        incident.setSourceType("customer_issue");
        incident.setSourceId(issue.getCustomerIssueId());
        Customer customer = issue.getCustomer();
        if (customer != null) {
            incident.setCustomerName(customer.getName());
            incident.setCustomerPhone(customer.getPhone());
        }
        if (issue.getBooking() != null) {
            incident.setLicensePlate(issue.getBooking().getLicensePlate());
        } else if (issue.getPass() != null) {
            incident.setLicensePlate(issue.getPass().getLicensePlate());
        }
        incident.setIncidentDescription(description);
        incident.setDamageSeverity(severity);
        incident.setEstimatedCost(estimatedCost != null ? estimatedCost : BigDecimal.ZERO);
        incident.setStatus("open");

        Integer incidentId = damageIncidentDao.createIncident(incident);
        issueDao.updateIssue(issue.getCustomerIssueId(), "escalated", null,
                "Escalated to damage incident #" + incidentId, staff);

        try {
            auditLogDao.record(staffId, "CUSTOMER_ISSUE_ESCALATED", "CustomerIssue",
                    String.valueOf(issue.getCustomerIssueId()), "damageIncidentId=" + incidentId);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"damageIncidentId\":" + incidentId + "}");
    }
}
