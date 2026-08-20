package controller.issue;

import controller.BaseHttpServlet;
import dao.CustomerIssueJpaController;
import dao.IssueAttachmentJpaController;
import dto.Customerissue;
import utils.JpaFactory;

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
        prepareJson(response);
        try {
            Integer customerId = CustomerIssueSupport.resolveCustomerId(request);
            if (customerId == null) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
                return;
            }
            List<Customerissue> issues = issueDao.findIssuesByCustomerId(customerId);
            StringBuilder json = new StringBuilder("{\"success\":true,\"issues\":[");
            for (int i = 0; i < issues.size(); i++) {
                if (i > 0) json.append(',');
                CustomerIssueSupport.appendIssueJson(json, issues.get(i), null,
                        issueAttachmentDao.findByIssueId(issues.get(i).getCustomerIssueId()),
                        request.getContextPath());
            }
            json.append("]}");
            response.getWriter().write(json.toString());
        } catch (RuntimeException exception) {
            log("Unable to load issues.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load issues.");
        }
    }
}
