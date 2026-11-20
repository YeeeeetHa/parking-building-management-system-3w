package controller.issue;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.BookingJpaController;
import dao.CustomerIssueJpaController;
import dao.CustomerJpaController;
import dao.IssueAttachmentJpaController;
import dao.MonthlyPassJpaController;
import dto.Booking;
import dto.Customer;
import dto.Customerissue;
import dto.IssueAttachment;
import dto.MonthlyPass;
import dto.Ticket;
import utils.GmailNotifier;
import utils.JpaFactory;
import utils.JsonResponse;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/**
 * Customer issue-create API.
 *
 * <p>POST /api/v1/customer/issues/create — creates an issue anchored to a
 * booking or a monthly pass.</p>
 */
@MultipartConfig(
    maxFileSize = 10 * 1024 * 1024,       // 10 MB per file
    maxRequestSize = 50 * 1024 * 1024,     // 50 MB total request
    fileSizeThreshold = 1024 * 1024        // 1 MB memory buffer before disk
)
@WebServlet(name = "CustomerIssueCreateController", urlPatterns = { "/api/v1/customer/issues/create" })
public class CustomerIssueCreateController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String UPLOAD_DIR_RELATIVE = "/uploads/issues";
    private static final long MAX_ATTACHMENT_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_ATTACHMENT_COUNT = 5;

    private final CustomerIssueJpaController issueDao = JpaFactory.getCustomerIssueController();
    private final IssueAttachmentJpaController issueAttachmentDao = JpaFactory.getIssueAttachmentController();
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
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        try {
            handleCreate(request, response);
        } catch (RuntimeException exception) {
            log("Unable to process issue request.", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to process issue request.");
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = CustomerIssueSupport.resolveCustomerId(request);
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

        Customerissue issue = new Customerissue();
        issue.setCustomer(customer);
        issue.setIssueType(issueType);
        issue.setDescription(description);
        issue.setPriority(CustomerIssueSupport.computePriority(issueType, description));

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

        // Save any uploaded evidence files.
        if (!attachmentParts.isEmpty()) {
            saveIssueAttachments(request, issueId, attachmentParts);
        }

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

        JsonResponse.created(response, "customerIssueId", issueId);
    }

    /* ── Attachment Handling ────────────────── */

    /**
     * Saves uploaded file parts to the filesystem and persists IssueAttachment records.
     */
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

            IssueAttachment attachment = new IssueAttachment();
            Customerissue issueRef = new Customerissue();
            issueRef.setCustomerIssueId(issueId);
            attachment.setIssue(issueRef);
            attachment.setFileName(submittedFileName);
            attachment.setFilePath(UPLOAD_DIR_RELATIVE + "/" + issueId + "/" + uniqueName);
            attachment.setFileType(mimeType);
            attachment.setFileSize(part.getSize());
            attachment.setUploadedAt(new java.util.Date());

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
