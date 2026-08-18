package controller.issue;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.BookingJpaController;
import dao.CustomerIssueJpaController;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dto.Booking;
import dto.Customer;
import dto.Customerissue;
import dto.MonthlyPass;
import dto.Ticket;
import utils.GmailNotifier;
import utils.JpaFactory;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Customer issue-create API.
 *
 * <p>POST /api/v1/customer/issues/create — creates an issue anchored to a
 * booking or a monthly pass.</p>
 */
@WebServlet(name = "CustomerIssueCreateController", urlPatterns = { "/api/v1/customer/issues/create" })
public class CustomerIssueCreateController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final MonthlyPassJpaController monthlyPassDao = JpaFactory.getMonthlyPassController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();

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
            handleCreate(request, response);
        } catch (RuntimeException exception) {
            log("Unable to process issue request.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue request.");
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = CustomerIssueSupport.resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
            return;
        }
        Customer customer = customerDao.findCustomer(customerId);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String body = CustomerIssueSupport.readBody(request);
        Integer bookingId = CustomerIssueSupport.positiveInteger(
                CustomerIssueSupport.value(request, body, "bookingId"));
        Integer passId = CustomerIssueSupport.positiveInteger(
                CustomerIssueSupport.value(request, body, "passId"));
        String issueType = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "issueType"));
        String description = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "description"));

        if (!CustomerIssueSupport.isAllowedIssueType(issueType)) {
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
        issue.setPriority(CustomerIssueSupport.computePriority(issueType, description));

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
        try {
            auditLogDao.record(null, "CUSTOMER_ISSUE_CREATED", "CustomerIssue",
                    String.valueOf(issueId), "type=" + issueType);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }

        // Best-effort confirmation email
        try {
            GmailNotifier.sendIssueConfirmation(customer, issueId, issueType);
        } catch (Exception ignored) {
            log("Failed to send issue confirmation email for #" + issueId);
        }

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"customerIssueId\":" + issueId + "}");
    }
}
