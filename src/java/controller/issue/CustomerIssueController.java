package controller.issue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.BookingJpaController;
import dao.CustomerIssueJpaController;
import dao.CustomerJpaController;
import dao.IssueAttachmentJpaController;
import dao.MonthlyPassJpaController;
import dto.Booking;
import dto.CaseAttachment;
import dto.Customer;
import dto.MonthlyPass;
import dto.SupportCase;
import dto.Ticket;
import utils.GmailNotifier;
import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Customer issue portal API:
 * <ul>
 *   <li>{@code GET  /api/v1/customer/issues} — list signed-in customer's own issues</li>
 *   <li>{@code GET  /api/v1/customer/issues/{id}} — view detail of one owned issue</li>
 *   <li>{@code POST /api/v1/customer/issues} — submit a new issue anchored to a booking or monthly pass</li>
 * </ul>
 */
@MultipartConfig(
    maxFileSize = 10 * 1024 * 1024,
    maxRequestSize = 50 * 1024 * 1024,
    fileSizeThreshold = 1024 * 1024
)
@WebServlet(name = "CustomerIssueController", urlPatterns = {
        "/api/v1/customer/issues",
        "/api/v1/customer/issues/*" })
public class CustomerIssueController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String UPLOAD_DIR_RELATIVE = "/uploads/issues";
    private static final long MAX_ATTACHMENT_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_ATTACHMENT_COUNT = 5;

    private final CustomerIssueJpaController issueDao = JpaFactory.get(CustomerIssueJpaController.class);
    private final IssueAttachmentJpaController issueAttachmentDao = JpaFactory.get(IssueAttachmentJpaController.class);
    private final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);
    private final BookingJpaController bookingDao = JpaFactory.get(BookingJpaController.class);
    private final MonthlyPassJpaController monthlyPassDao = JpaFactory.get(MonthlyPassJpaController.class);
    private final AuditlogJpaController auditLogDao = JpaFactory.get(AuditlogJpaController.class);

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        try {
            Integer customerId = resolveCustomerId(request);
            if (customerId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
                return;
            }
            String contextPath = request.getContextPath();
            String[] segs = pathSegments(request);
            if (segs.length == 0) {
                List<SupportCase> issues = issueDao.findIssuesByCustomerId(customerId);
                JsonResponse.ok(response, "issues", JsonResponse.mapList(issues, issue ->
                        CustomerIssueSupport.issueMap(issue, null,
                                issueAttachmentDao.findByIssueId(issue.getCaseId()), contextPath)));
                return;
            }
            if (segs.length == 1) {
                Integer issueId = CustomerIssueSupport.parseId(request.getPathInfo());
                if (issueId == null) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid issue ID.");
                    return;
                }
                SupportCase issue = issueDao.findIssue(issueId);
                if (issue == null || issue.getCustomer() == null
                        || !customerId.equals(issue.getCustomer().getCustomerId())) {
                    JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Issue not found.");
                    return;
                }
                JsonResponse.ok(response, "issue", CustomerIssueSupport.issueMap(
                        issue, null, issueAttachmentDao.findByIssueId(issue.getCaseId()),
                        contextPath));
                return;
            }
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (RuntimeException exception) {
            log("Unable to load issues.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load issues.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        try {
            if (pathSegments(request).length != 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            handleCreate(request, response);
        } catch (RuntimeException exception) {
            log("Unable to process issue request.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue request.");
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
            return;
        }
        Customer customer = customerDao.findCustomer(customerId);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        boolean isMultipart = request.getContentType() != null
                && request.getContentType().toLowerCase(Locale.ROOT).startsWith("multipart/");
        String body = isMultipart ? "" : CustomerIssueSupport.readBody(request);

        Integer bookingId = CustomerIssueSupport.positiveInteger(
                CustomerIssueSupport.value(request, body, "bookingId"));
        Integer passId = CustomerIssueSupport.positiveInteger(
                CustomerIssueSupport.value(request, body, "passId"));
        String issueType = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "issueType"));
        String description = CustomerIssueSupport.trim(
                CustomerIssueSupport.value(request, body, "description"));

        if (!CustomerIssueSupport.isAllowedIssueType(issueType)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "A valid issue type is required.");
            return;
        }
        if (description.isEmpty() || description.length() > 1000) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A description between 1 and 1000 characters is required.");
            return;
        }
        if (bookingId == null && passId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "An issue must be linked to a booking or a monthly pass.");
            return;
        }

        List<Part> attachmentParts = new ArrayList<>();
        if (isMultipart) {
            try {
                for (Part part : request.getParts()) {
                    if ("attachments".equals(part.getName()) && part.getSize() > 0) {
                        attachmentParts.add(part);
                    }
                }
            } catch (ServletException exception) {
                log("Unable to read multipart attachments", exception);
            }
        }

        SupportCase issue = new SupportCase();
        issue.setCaseCategory("ISSUE");
        issue.setCustomer(customer);
        issue.setCaseType(issueType);
        issue.setContent(description);
        issue.setPriority(CustomerIssueSupport.computePriority(issueType, description));
        issue.setStatus("OPEN");

        if (bookingId != null) {
            Booking booking = bookingDao.findBookingDetails(bookingId);
            if (booking == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Booking not found.");
                return;
            }
            boolean owns = booking.getCustomer() != null
                    && customerId.equals(booking.getCustomer().getCustomerId());
            if (!owns) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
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
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Monthly pass not found.");
                return;
            }
            boolean owns = pass.getCustomer() != null
                    && customerId.equals(pass.getCustomer().getCustomerId());
            if (!owns) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                        "This monthly pass does not belong to the signed-in account.");
                return;
            }
            issue.setPass(pass);
        }

        Integer issueId = issueDao.createIssue(issue);
        if (!attachmentParts.isEmpty()) {
            saveIssueAttachments(request, issueId, attachmentParts);
        }

        try {
            auditLogDao.record(null, "CUSTOMER_ISSUE_CREATED", "CustomerIssue",
                    String.valueOf(issueId), "type=" + issueType);
        } catch (RuntimeException exception) {
            log("Issue action succeeded but audit logging failed", exception);
        }

        try {
            GmailNotifier.sendIssueConfirmation(customer, issueId, issueType);
        } catch (Exception ignored) {
            log("Failed to send issue confirmation email for #" + issueId);
        }

        JsonResponse.created(response, "customerIssueId", issueId);
    }

    private void saveIssueAttachments(HttpServletRequest request, Integer issueId,
                                      List<Part> parts) throws IOException {
        String uploadRoot = request.getServletContext().getRealPath(UPLOAD_DIR_RELATIVE);
        if (uploadRoot == null || uploadRoot.trim().isEmpty()) {
            uploadRoot = new File("web", UPLOAD_DIR_RELATIVE).getAbsolutePath();
        }
        File issueDir = new File(uploadRoot, String.valueOf(issueId));
        if (!issueDir.exists()) {
            issueDir.mkdirs();
        }

        int count = 0;
        for (Part part : parts) {
            if (count >= MAX_ATTACHMENT_COUNT) break;

            String submittedFileName = extractFileName(part);
            if (submittedFileName == null || submittedFileName.isEmpty()) continue;

            String mimeType = part.getContentType();
            if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/"))) {
                continue;
            }
            if (part.getSize() > MAX_ATTACHMENT_SIZE_BYTES) {
                continue;
            }

            String ext = "";
            int dotIdx = submittedFileName.lastIndexOf('.');
            if (dotIdx >= 0) ext = submittedFileName.substring(dotIdx);
            String uniqueName = UUID.randomUUID().toString() + ext;

            File destFile = new File(issueDir, uniqueName);
            Files.copy(part.getInputStream(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

            CaseAttachment attachment = new CaseAttachment();
            SupportCase issueRef = new SupportCase();
            issueRef.setCaseId(issueId);
            attachment.setSupportCase(issueRef);
            attachment.setFileName(submittedFileName);
            attachment.setFilePath(UPLOAD_DIR_RELATIVE + "/" + issueId + "/" + uniqueName);
            attachment.setFileType(mimeType);
            attachment.setFileSizeBytes((int) Math.min(Integer.MAX_VALUE, part.getSize()));
            attachment.setUploadedAt(new Date());

            issueAttachmentDao.create(attachment);
            count++;
        }
    }

    private String extractFileName(Part part) {
        String disposition = part.getHeader("content-disposition");
        if (disposition == null) return null;
        for (String token : disposition.split(";")) {
            token = token.trim();
            if (token.startsWith("filename")) {
                String name = token.substring(token.indexOf('=') + 1).trim();
                return name.replaceAll("^\"|\"$", "");
            }
        }
        return null;
    }
}
