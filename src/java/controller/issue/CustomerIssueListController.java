package controller.issue;

import controller.BaseHttpServlet;
import dao.CustomerIssueJpaController;
import dao.IssueAttachmentJpaController;
import dto.Customerissue;
import utils.JpaFactory;
import utils.JsonResponse;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Customer issue-list API.
 *
 * <p>GET /api/v1/customer/issues — the signed-in customer's own issues,
 * newest first.</p>
 */
@WebServlet(name = "CustomerIssueListController", urlPatterns = { "/api/v1/customer/issues" })
public class CustomerIssueListController extends BaseHttpServlet {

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
        JsonResponse.prepare(response);
        try {
            Integer customerId = CustomerIssueSupport.resolveCustomerId(request);
            if (customerId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
                return;
            }
            String contextPath = request.getContextPath();
            List<Customerissue> issues = issueDao.findIssuesByCustomerId(customerId);
            JsonResponse.ok(response, "issues", JsonResponse.mapList(issues, issue ->
                    CustomerIssueSupport.issueMap(issue, null,
                            issueAttachmentDao.findByIssueId(issue.getCustomerIssueId()), contextPath)));
        } catch (RuntimeException exception) {
            log("Unable to load issues.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load issues.");
        }
    }
}
