package controller.issue;

import controller.BaseHttpServlet;
import dao.CustomerIssueJpaController;
import dao.IssueAttachmentJpaController;
import dto.Customerissue;
import dto.Ticket;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Staff issue-queue API.
 *
 * <p>GET /api/v1/staff/issues — filterable queue
 * {@code ?status=&type=&priority=&q=}; each item embeds a {@code session}
 * block. Roles: manager, staff, attendant.</p>
 */
@WebServlet(name = "StaffIssueQueueController", urlPatterns = { "/api/v1/staff/issues" })
public class StaffIssueQueueController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final IssueAttachmentJpaController issueAttachmentDao = JpaFactory.getIssueAttachmentController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected String getAllowedMethods() {
        return "GET, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        try {
            String token = AuthUtils.requireRole(request, response, sessionDao,
                    "manager", "staff", "attendant");
            if (token == null) return;

            String statusFilter = CustomerIssueSupport.lower(
                    CustomerIssueSupport.trim(request.getParameter("status")));
            String typeFilter = CustomerIssueSupport.lower(
                    CustomerIssueSupport.trim(request.getParameter("type")));
            String priorityFilter = CustomerIssueSupport.lower(
                    CustomerIssueSupport.trim(request.getParameter("priority")));
            String q = CustomerIssueSupport.lower(
                    CustomerIssueSupport.trim(request.getParameter("q")));

            String contextPath = request.getContextPath();
            List<Customerissue> issues = issueDao.findAllIssues();
            List<Object> items = new ArrayList<>();
            for (Customerissue issue : issues) {
                if (!statusFilter.isEmpty() && !"all".equals(statusFilter)
                        && !statusFilter.equals(CustomerIssueSupport.lower(issue.getStatus()))) continue;
                if (!typeFilter.isEmpty() && !"all".equals(typeFilter)
                        && !typeFilter.equals(CustomerIssueSupport.lower(issue.getIssueType()))) continue;
                if (!priorityFilter.isEmpty() && !"all".equals(priorityFilter)
                        && !priorityFilter.equals(CustomerIssueSupport.lower(issue.getPriority()))) continue;
                if (!q.isEmpty() && !CustomerIssueSupport.matchesQuery(issue, q)) continue;
                Ticket latestTicket = issue.getBooking() != null
                        ? issueDao.findLatestTicketByBookingId(issue.getBooking().getBookingId()) : null;
                items.add(CustomerIssueSupport.issueMap(
                        issue, CustomerIssueSupport.sessionMap(issue, latestTicket),
                        issueAttachmentDao.findByIssueId(issue.getCustomerIssueId()), contextPath));
            }
            JsonResponse.ok(response, "items", items);
        } catch (RuntimeException exception) {
            log("Unable to load issues.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load issues.");
        }
    }
}
