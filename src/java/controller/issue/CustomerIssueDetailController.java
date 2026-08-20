package controller.issue;

import controller.BaseHttpServlet;
import dao.CustomerIssueJpaController;
import dao.IssueAttachmentJpaController;
import dto.Customerissue;
import utils.JpaFactory;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Customer issue-detail API.
 *
 * <p>GET /api/v1/customer/issues/{id} — one issue, ownership-checked.</p>
 */
@WebServlet(name = "CustomerIssueDetailController", urlPatterns = { "/api/v1/customer/issues/*" })
public class CustomerIssueDetailController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final IssueAttachmentJpaController issueAttachmentDao = JpaFactory.getIssueAttachmentController();

    @Override
    protected String getAllowedMethods() {
        return "GET, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            Integer customerId = CustomerIssueSupport.resolveCustomerId(request);
            if (customerId == null) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
                return;
            }
            Integer issueId = CustomerIssueSupport.parseId(request.getPathInfo());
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
            CustomerIssueSupport.appendIssueJson(json, issue, null,
                    issueAttachmentDao.findByIssueId(issue.getCustomerIssueId()),
                    request.getContextPath());
            json.append('}');
            response.getWriter().write(json.toString());
        } catch (RuntimeException exception) {
            log("Unable to load issues.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load issues.");
        }
    }
}
