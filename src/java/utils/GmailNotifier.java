package utils;

import dao.SystemConfigJpaController;
import java.io.File;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Unified email notification facade for customer & staff communications.
 */
public final class GmailNotifier {
    private static final Logger LOGGER = Logger.getLogger(GmailNotifier.class.getName());
    private static final EmailService EMAIL = EmailService.DEFAULT;

    // Theme palettes: { headerBg, boxBg, boxBorder, boxTitleColor }
    private static final String[] THEME_TEAL  = {"#0f8b82", "#eef9f8", "#bfe4e0", "#0a6e68"};
    private static final String[] THEME_ALERT = {"#d92d20", "#fff1f2", "#fecdd3", "#b42318"};
    private static final String[] THEME_AMBER = {"#b54708", "#fffaeb", "#fedf89", "#b54708"};

    private GmailNotifier() { }

    /* ── Feedback & Support Issues ──────────────────────────────────────────── */

    public static boolean sendFeedbackConfirmation(dto.SupportCase feedback,
            List<dto.CaseAttachment> attachments, String webRoot) {
        if (feedback == null) return false;
        StringBuilder body = new StringBuilder()
                .append("Hello ").append(safe(feedback.getCustomerDisplayName())).append(",\r\n\r\n")
                .append("Thank you for your feedback #").append(feedback.getCaseId())
                .append(". We have received it and our team will review it shortly.\r\n\r\n")
                .append("Your submitted information:\r\n")
                .append("- Feedback type: ").append(safe(feedback.getCaseType())).append("\r\n")
                .append("- Message: ").append(safe(feedback.getContent())).append("\r\n");

        List<EmailService.Attachment> files = new ArrayList<>();
        if (attachments != null && !attachments.isEmpty()) {
            body.append("- Attachments:\r\n");
            for (dto.CaseAttachment att : attachments) {
                long kb = (att.getFileSizeBytes() == null ? 0L : att.getFileSizeBytes()) / 1024;
                body.append("    * ").append(safe(att.getFileName())).append(" (").append(kb).append(" KB)\r\n");
                if (webRoot != null && !HelperUtils.blank(att.getFilePath())) {
                    try {
                        File f = new File(webRoot, att.getFilePath().replaceFirst("^/+", ""));
                        if (f.isFile()) {
                            files.add(new EmailService.Attachment(
                                    att.getFileName(), att.getFileType(), Files.readAllBytes(f.toPath())));
                        }
                    } catch (Exception ignored) { }
                }
            }
        }
        body.append("\r\nWe will get back to you after our team reviews your feedback.\r\n\r\n")
            .append("Thank you for helping us improve SmartParking.\r\n\r\nSmartParking");
        return EMAIL.sendPlainTextWithAttachments(feedback.getCustomerDisplayEmail(),
                "SmartParking - Feedback #" + feedback.getCaseId() + " received", body.toString(), files);
    }

    public static boolean sendFeedbackProcessing(dto.SupportCase feedback) {
        if (feedback == null) return false;
        return EMAIL.sendPlainText(feedback.getCustomerDisplayEmail(),
                "SmartParking - Feedback #" + feedback.getCaseId() + " is being processed",
                "Hello " + safe(feedback.getCustomerDisplayName()) + ",\r\n\r\n"
                + "We have received your feedback #" + feedback.getCaseId()
                + " and our team is now working on it.\r\n\r\n"
                + "We will get back to you with the outcome as soon as possible.\r\n\r\n"
                + "Thank you for helping us improve SmartParking.\r\n\r\nSmartParking");
    }

    public static boolean sendFeedbackResolution(dto.SupportCase feedback, String decision, String reply) {
        if (feedback == null) return false;
        boolean confirmed = "Confirmed".equalsIgnoreCase(decision) || "RESOLVED".equalsIgnoreCase(decision);
        String intro = confirmed
                ? "Good news - after review, your feedback #" + feedback.getCaseId()
                  + " has been confirmed and we are acting on it."
                : "Thank you for your feedback #" + feedback.getCaseId()
                  + ". After careful review, the issue you reported could not be confirmed this time.\r\n\r\n"
                  + "Your feedback still helps us improve our service, and we really appreciate it.";
        return EMAIL.sendPlainText(feedback.getCustomerDisplayEmail(),
                "SmartParking - Feedback #" + feedback.getCaseId() + (confirmed ? " confirmed" : " review result"),
                "Hello " + safe(feedback.getCustomerDisplayName()) + ",\r\n\r\n" + intro
                + "\r\n\r\nOur reply:\r\n" + safe(reply)
                + "\r\n\r\nPlease keep sending us feedback - every suggestion helps us serve you better.\r\n\r\nSmartParking");
    }

    public static boolean sendIssueConfirmation(dto.Customer customer, Integer issueId, String issueType) {
        if (customer == null || HelperUtils.blank(customer.getEmail())) return false;
        return EMAIL.sendPlainText(customer.getEmail(),
                "SmartParking - Issue #" + issueId + " received",
                "Hello " + safe(customer.getName()) + ",\r\n\r\n"
                + "We have received your issue #" + issueId + " and our staff are looking into it.\r\n\r\n"
                + "Issue type: " + safe(issueType) + "\r\n\r\n"
                + "Our staff will contact you as soon as possible.\r\n\r\nSmartParking");
    }

    public static boolean sendIssueResponse(dto.SupportCase issue, String status) {
        if (issue == null || issue.getCustomer() == null || HelperUtils.blank(issue.getCustomer().getEmail())) {
            return false;
        }
        String resp = HelperUtils.blank(issue.getStaffResponse())
                ? "No additional note was provided." : safe(issue.getStaffResponse());
        return EMAIL.sendPlainText(issue.getCustomer().getEmail(),
                "SmartParking - Update on issue #" + issue.getCaseId(),
                "Hello " + safe(issue.getCustomer().getName()) + ",\r\n\r\n"
                + "Our staff have updated your issue #" + issue.getCaseId() + ".\r\n"
                + "Status: " + readable(status) + "\r\n"
                + "Staff response: " + resp + "\r\n\r\nThank you for contacting SmartParking.\r\n\r\nSmartParking");
    }

    /* ── OTP Verification Emails ────────────────────────────────────────────── */

    public static boolean sendPasswordResetOtp(String recipient, String name, String otp) {
        return sendOtp(recipient, name, otp, "SmartParking - Password reset code",
                "Password reset verification",
                "A password reset was requested for your SmartParking staff account. Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.",
                "reset");
    }

    public static boolean sendCustomerPasswordResetOtp(String recipient, String name, String otp) {
        return sendOtp(recipient, name, otp, "SmartParking - Password reset code",
                "Password reset verification",
                "A password reset was requested for your SmartParking customer account. Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.",
                "reset");
    }

    public static boolean sendCustomerRegisterOtp(String recipient, String name, String otp) {
        return sendOtp(recipient, name, otp, "SmartParking - Account verification code",
                "Account verification",
                "Use the verification code below to complete creating your SmartParking customer account. This code expires in <strong>5 minutes</strong>.",
                "registration");
    }

    public static boolean sendCustomerEmailChangeOtp(String recipient, String name, String otp) {
        return sendOtp(recipient, name, otp, "SmartParking - Email change verification code",
                "Email change verification",
                "Use the verification code below to complete changing your SmartParking account email. This code expires in <strong>5 minutes</strong>.",
                "change");
    }

    public static boolean sendBookingTrackOtp(String recipient, String name, String otp) {
        return EMAIL.sendPlainText(recipient, "SmartParking - Booking lookup code",
                "Hello " + safe(HelperUtils.blank(name) ? "there" : name) + ",\r\n\r\n"
                + "Use this verification code to view your SmartParking bookings:\r\n\r\n" + otp + "\r\n\r\n"
                + "This code expires in 5 minutes. Do not share it with anyone.\r\n\r\nSmartParking");
    }

    private static boolean sendOtp(String to, String name, String otp,
            String subject, String subtitle, String introHtml, String actionNoun) {
        String display = HelperUtils.blank(name) ? "there" : safe(name);
        String body = "<p style=\"margin:0 0 14px\">Hello " + html(display) + ",</p>"
                + "<p style=\"margin:0 0 20px;color:#334155\">" + introHtml + "</p>"
                + "<div style=\"background:#eef9f8;border:1px solid #99d9d4;border-radius:10px;padding:22px 0;text-align:center;margin:0 0 22px\">"
                + "<div style=\"font-size:13px;color:#667085;margin-bottom:8px;letter-spacing:.5px\">VERIFICATION CODE</div>"
                + "<div style=\"font-size:40px;font-weight:700;letter-spacing:10px;color:#0a6e68\">" + html(otp) + "</div></div>"
                + "<p style=\"font-size:13px;color:#667085;margin:0 0 8px\">&#9679; This code is valid for 5 minutes only.</p>"
                + "<p style=\"font-size:13px;color:#667085;margin:0 0 8px\">&#9679; Do not share this code with anyone.</p>"
                + "<p style=\"font-size:13px;color:#667085;margin:0\">&#9679; If you did not request this " + actionNoun + ", you can safely ignore this email.</p>";
        return EMAIL.sendOtpHtml(to, subject, htmlLayout("#0f8b82", subtitle, body), safe(otp));
    }

    /* ── Booking Confirmation & Cancellation Receipts ───────────────────────── */

    public static boolean sendBookingConfirmation(dto.Booking booking, dao.TicketJpaController.TicketView ticket, long amount) {
        if (booking == null || ticket == null) return false;
        try {
            String slot = !HelperUtils.blank(ticket.getSlotCode()) ? ticket.getSlotCode()
                    : (booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "");
            String vehicleType = (booking.getVehicleTypeId() != null && !HelperUtils.blank(booking.getVehicleTypeId().getTypeName()))
                    ? booking.getVehicleTypeId().getTypeName() : "";
            String ticketCode = HelperUtils.blank(ticket.getTicketCode()) ? "#" + ticket.getTicketId() : ticket.getTicketCode();
            String useLink = siteBaseUrl() + "/customer/use?code=" + urlEncode(ticket.getTicketCode())
                    + "&key=" + urlEncode(ticket.getClaimToken());

            byte[] qrBytes = null;
            try {
                qrBytes = QrCodePng.generate(ticket.getQrText(), 6, 2);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Failed to generate QR code PNG bytes for email.", e);
            }

            String qrHtml = qrBytes == null ? "" : "<div style=\"text-align:center;margin-bottom:20px\">"
                    + "<div style=\"font-size:14px;font-weight:700;color:#0f8b82;margin-bottom:8px\">Scan QR at Gate</div>"
                    + "<img src=\"cid:ticket-qr\" width=\"180\" height=\"180\" style=\"border:1px solid #dbe5e8;padding:8px;background:#fff;border-radius:10px;display:inline-block\" alt=\"Ticket QR Code\" /></div>";

            String detailsBox = rowsBox("#eef9f8", "#bfe4e0",
                    "Ticket code", ticketCode,
                    "Booking ID", "#" + booking.getBookingId(),
                    "Customer", booking.getCustomerName(),
                    "License plate", booking.getLicensePlate(),
                    "Vehicle type", vehicleType,
                    "Parking slot", slot,
                    "Arrival", formatDateTime(booking.getTargetTime()),
                    "Departure", formatDateTime(booking.getDepartureTime()),
                    "Payment", displayPaymentMethod(booking.getPaymentMethod()) + " - " + formatVnd(Math.max(0L, amount)),
                    "Ticket status", ticket.getStatus());

            String body = "<p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your booking was completed successfully. Keep this email — scan the QR code below at the entry gate.</p>"
                    + qrHtml + detailsBox
                    + "<div style=\"background:#f8fafc;border:1px dashed #b6c4c9;border-radius:10px;padding:14px 18px;margin:0 0 20px\">"
                    + "<div style=\"font-size:13px;font-weight:700;color:#172033;margin-bottom:6px\">Manual check-out code (QR payload)</div>"
                    + "<div style=\"font-family:Consolas,Menlo,monospace;font-size:13px;color:#0f3d5c;word-break:break-all;background:#fff;border:1px solid #dbe5e8;border-radius:6px;padding:10px 12px\">" + html(ticket.getQrText()) + "</div>"
                    + "<div style=\"margin-top:6px;font-size:12px;color:#667085\">If you cannot scan your QR, give this code to the staff for manual check-out. Do not share it with anyone.</div></div>"
                    + "<div style=\"text-align:center;margin:24px 0\"><a href=\"" + html(useLink)
                    + "\" style=\"display:inline-block;background:#0f8b82;color:#fff;text-decoration:none;font-weight:700;padding:14px 28px;border-radius:8px\">Use booking</a>"
                    + "<div style=\"margin-top:10px;font-size:12px;color:#667085\">This QR is valid for your entire stay — do not share this email.</div></div>"
                    + "<p style=\"font-size:13px;color:#667085\">Do not share this email. It is the access credential for your ticket.</p>";

            String subject = "SmartParking - Ticket #" + ticket.getTicketId() + " confirmed";
            String fullHtml = htmlLayout("#0f8b82", "Your parking ticket is ready", body);
            return qrBytes != null
                    ? EMAIL.sendHtmlWithInlinePng(booking.getCustomerEmail(), subject, fullHtml, qrBytes, "ticket-qr", "ticket-qr.png")
                    : EMAIL.sendHtml(booking.getCustomerEmail(), subject, fullHtml);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Booking confirmation email could not be prepared.", e);
            return false;
        }
    }

    public static boolean sendCancellationRefundEmail(dto.Booking booking, BigDecimal refundAmount, double refundPercentage) {
        if (booking == null) return false;
        try {
            String refundAmtText = formatVnd(refundAmount);
            boolean refundable = refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) > 0;
            String detailsBox = rowsBox("#fff1f2", "#fecdd3",
                    "Booking ID", "#" + booking.getBookingId(),
                    "License plate", booking.getLicensePlate(),
                    "Vehicle type", booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getTypeName() : "",
                    "Parking slot", booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "",
                    "Arrival Window", formatDateTime(booking.getTargetTime()),
                    "Payment Method", displayPaymentMethod(booking.getPaymentMethod()),
                    "Refund Rate", (int) (refundPercentage * 100) + "%",
                    "Refund Amount", refundAmtText);

            String body = "<p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your parking booking has been successfully cancelled at your request. Below are your booking and refund details:</p>"
                    + detailsBox
                    + "<p style=\"font-weight:bold;color:#9f1239\">Refund information</p>"
                    + "<p style=\"font-size:14px;color:#334155\">"
                    + (refundable
                        ? "Your eligible refund of <b>" + refundAmtText + "</b> has been recorded for review. The refund team will process the credit back to the original payment method."
                        : "No prepaid amount was found for this booking, so no monetary refund is due.")
                    + "</p><p style=\"font-size:13px;color:#667085\">If you did not request this cancellation or have any questions, please contact our support.</p>";

            return EMAIL.sendHtml(booking.getCustomerEmail(),
                    "SmartParking - Booking #" + booking.getBookingId() + " cancellation confirmed",
                    htmlLayout("#e11d48", "Booking cancellation confirmed", body));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Cancellation refund email could not be prepared.", e);
            return false;
        }
    }

    /* ── Staff Account & Vehicle Ownership Dispute Notices ──────────────────── */

    public static boolean sendStaffAccountRemovalHtml(String recipient, String name, String reason) {
        return sendNotice(recipient, name, THEME_ALERT,
                "SmartParking - Employee Account Deactivation Notice", "Employee Account Deactivation Notice",
                "<p>This notification is to inform you that your SmartParking staff account has been deactivated and removed by the administration team.</p>",
                "Reason for account removal:", "<div style=\"color:#475467;line-height:1.5\">" + html(reason) + "</div>",
                "If you have questions regarding this action or believe it occurred in error, please reach out directly to the system administrators.");
    }

    public static boolean sendStaffAccountLockHtml(String recipient, String name, String reason) {
        return sendNotice(recipient, name, THEME_AMBER,
                "SmartParking - Employee Account Access Suspended", "Employee Account Access Suspended",
                "<p>This notification is to inform you that your SmartParking staff account access has been temporarily suspended by the administration team.</p>",
                "Reason for account suspension:", "<div style=\"color:#475467;line-height:1.5\">" + html(reason) + "</div>",
                "While your account is suspended, you will not be able to log in or access the system. Please reach out to your manager or system administration for assistance.");
    }

    public static boolean sendDisputeStartDisputer(String recipient, String disputerName, String licensePlate) {
        return sendNotice(recipient, disputerName, THEME_TEAL,
                "SmartParking - Vehicle Ownership Dispute Initiated", "Ownership Dispute Initiated",
                "<p>Your ownership dispute and transfer request for the vehicle with license plate <b>" + html(licensePlate) + "</b> has been successfully submitted.</p>",
                "Current Status:", "<p style=\"margin:0;color:#475467;line-height:1.5\">The dispute is currently <b>Pending Manager Review</b>. We are verifying the registration documents you provided. You will receive another notification email as soon as the manager makes a decision.</p>",
                null);
    }

    public static boolean sendDisputeStartOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        return sendNotice(recipient, originalOwnerName, THEME_ALERT,
                "SmartParking - Vehicle Ownership Dispute Filed Notification", "Ownership Dispute Filed",
                "<p>This is to inform you that another customer has filed an ownership dispute for the vehicle with license plate <b>" + html(licensePlate) + "</b> currently registered to your account.</p>",
                "What is happening:", "<p style=\"margin:0;color:#475467;line-height:1.5\">A manager is currently reviewing the ownership documents provided by the disputing party. No changes have been made to your account yet, and your active bookings remain unaffected during the review process.</p>",
                "If you have any questions or wish to provide proof of ownership, please contact our support team immediately.");
    }

    public static boolean sendDisputeSettleRejectedDisputer(String recipient, String disputerName, String licensePlate, String note) {
        String noteText = HelperUtils.blank(note) ? "No additional details were provided." : html(note);
        return sendNotice(recipient, disputerName, THEME_ALERT,
                "SmartParking - Vehicle Ownership Dispute Rejected", "Dispute Request Rejected",
                "<p>We regret to inform you that your ownership dispute and transfer request for license plate <b>" + html(licensePlate) + "</b> has been <b>rejected</b> by the manager after reviewing the submitted details.</p>",
                "Manager Notes:", "<p style=\"margin:0;color:#475467;line-height:1.5\">" + noteText + "</p>",
                "If you believe this decision was made in error, you may resubmit the dispute with additional valid documentation.");
    }

    public static boolean sendDisputeSettleRejectedOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        return sendNotice(recipient, originalOwnerName, THEME_TEAL,
                "SmartParking - Vehicle Ownership Dispute Resolved", "Ownership Dispute Resolved",
                "<p>Great news! The ownership dispute filed by another customer for your vehicle with license plate <b>" + html(licensePlate) + "</b> has been <b>rejected</b> by our manager.</p>",
                "Resolution Details:", "<p style=\"margin:0;color:#334155;line-height:1.5\">Your ownership of vehicle <b>" + html(licensePlate) + "</b> remains fully intact. Your active bookings are unchanged.</p>",
                null);
    }

    public static boolean sendVehicleTransferOldOwner(String recipient, String name, String licensePlate) {
        return sendNotice(recipient, name, THEME_ALERT,
                "SmartParking - Vehicle Ownership Transfer Notice", "Vehicle Ownership Transfer Notice",
                "<p>This is to inform you that the ownership of the vehicle with license plate <b>" + html(licensePlate) + "</b> has been transferred to another customer account following a dispute/proof verification review.</p>",
                "Impact on your account:",
                "<ul style=\"margin:0;padding-left:20px;color:#475467;line-height:1.5\">"
                        + "<li>This vehicle is no longer registered under your account.</li>"
                        + "<li>Any active or pending bookings for this license plate have been cancelled.</li></ul>",
                "If you believe this transfer was made in error or have any questions, please contact our support team immediately.");
    }

    public static boolean sendVehicleTransferNewOwner(String recipient, String name, String licensePlate) {
        return sendNotice(recipient, name, THEME_TEAL,
                "SmartParking - Vehicle Ownership Transfer Approved", "Ownership Transfer Approved",
                "<p>Great news! Your vehicle ownership dispute and transfer request for license plate <b>" + html(licensePlate) + "</b> has been reviewed and <b>approved</b> by our manager.</p>",
                "Transfer Details:",
                "<ul style=\"margin:0;padding-left:20px;color:#334155;line-height:1.5\">"
                        + "<li>Vehicle with plate <b>" + html(licensePlate) + "</b> is now successfully registered to your account.</li>"
                        + "<li>Any of your pending bookings for this plate have been activated.</li></ul>",
                "You can now view this vehicle directly from your Customer Dashboard.");
    }

    /* ── HTML & Formatting Helpers ──────────────────────────────────────────── */

    private static boolean sendNotice(String to, String name, String[] theme,
            String subject, String subtitle, String introHtml, String boxTitle, String boxContentHtml, String footerNote) {
        if (HelperUtils.blank(to)) return false;
        String box = "<div style=\"background:" + theme[1] + ";border:1px solid " + theme[2] + ";border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:" + theme[3] + ";font-weight:700;margin-bottom:6px\">" + boxTitle + "</div>"
                + boxContentHtml + "</div>";
        String footer = footerNote == null ? "" : "<p style=\"font-size:13px;color:#667085\">" + footerNote + "</p>";
        String body = "<p>Hello <strong>" + html(name) + "</strong>,</p>" + introHtml + box + footer
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>";
        return EMAIL.sendHtml(to, subject, htmlLayout(theme[0], subtitle, body));
    }

    private static String htmlLayout(String headerColor, String subtitle, String bodyHtml) {
        return "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:" + headerColor + ";color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">" + subtitle + "</div></div>"
                + "<div style=\"padding:26px 28px\">" + bodyHtml + "</div></div></body></html>";
    }

    private static String rowsBox(String bg, String border, String... kv) {
        StringBuilder sb = new StringBuilder("<div style=\"background:").append(bg)
                .append(";border:1px solid ").append(border)
                .append(";border-radius:10px;padding:18px;margin:20px 0\">");
        for (int i = 0; i + 1 < kv.length; i += 2) {
            sb.append("<div style=\"display:flex;padding:6px 0;border-bottom:1px solid #d7ece9\">")
              .append("<span style=\"width:145px;color:#667085\">").append(html(kv[i])).append("</span>")
              .append("<strong style=\"flex:1\">").append(html(kv[i + 1])).append("</strong></div>");
        }
        return sb.append("</div>").toString();
    }

    private static String siteBaseUrl() {
        try {
            String v = JpaFactory.get(SystemConfigJpaController.class).getValue("PUBLIC_SITE_BASE_URL");
            if (!HelperUtils.blank(v)) return v.trim().replaceAll("/+$", "");
        } catch (Exception ignored) { }
        return "http://localhost:5173";
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(HelperUtils.blank(value) ? "" : value, "UTF-8");
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String formatVnd(Number amount) {
        return NumberFormat.getCurrencyInstance(new Locale("vi", "VN")).format(amount);
    }

    private static String formatDateTime(Date value) {
        return value == null ? "" : new SimpleDateFormat("dd/MM/yyyy HH:mm").format(value);
    }

    private static String html(String value) {
        return HelperUtils.escapeHtml(safe(value));
    }

    private static String readable(String value) {
        if (HelperUtils.blank(value)) return "Updated";
        String n = safe(value).replace('_', ' ').replace('-', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    private static String displayPaymentMethod(String value) {
        String n = safe(value).trim().replace(' ', '_').replace('-', '_');
        if ("VNPAY".equalsIgnoreCase(n) || "VNPAY_SANDBOX".equalsIgnoreCase(n)) return "VNPay";
        return HelperUtils.blank(value) ? "Cash" : safe(value).replace('_', ' ');
    }

    private static String safe(String value) {
        return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
    }
}
