package utils;

import dao.SystemConfigJpaController;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Notification facade retained for existing callers. SMTP delivery is handled
 * by the configurable EmailService shared with the password-reset OTP flow.
 */
public final class GmailNotifier {
    private static final Logger LOGGER = Logger.getLogger(GmailNotifier.class.getName());
    private static final EmailService EMAIL_SERVICE =
            new EmailService(SmtpSettings.fromEnvironment());

    private GmailNotifier() { }

    /**
     * Sends an immediate confirmation email after a customer submits feedback,
     * echoing their submitted information and listing any attachments.
     *
     * @param feedback    the submitted feedback
     * @param attachments the saved file attachments (may be null or empty)
     * @return true if the email was delivered
     */
    public static boolean sendFeedbackConfirmation(dto.SupportCase feedback,
            java.util.List<dto.CaseAttachment> attachments, String webRoot) {
        if (feedback == null) return false;
        StringBuilder body = new StringBuilder();
        body.append("Hello ").append(safe(feedback.getCustomerDisplayName())).append(",\r\n\r\n")
            .append("Thank you for your feedback #").append(feedback.getCaseId())
            .append(". We have received it and our team will review it shortly.\r\n\r\n")
            .append("Your submitted information:\r\n")
            .append("- Feedback type: ").append(safe(feedback.getCaseType())).append("\r\n")
            .append("- Message: ").append(safe(feedback.getContent())).append("\r\n");

        java.util.List<EmailService.Attachment> fileAttachments = new java.util.ArrayList<>();
        if (attachments != null && !attachments.isEmpty()) {
            body.append("- Attachments:\r\n");
            for (dto.CaseAttachment att : attachments) {
                long kb = (att.getFileSizeBytes() == null ? 0L : att.getFileSizeBytes()) / 1024;
                body.append("    * ").append(safe(att.getFileName()))
                    .append(" (").append(kb).append(" KB)\r\n");

                if (webRoot != null && !HelperUtils.blank(att.getFilePath())) {
                    try {
                        String relative = att.getFilePath();
                        while (relative.startsWith("/")) relative = relative.substring(1);
                        java.io.File file = new java.io.File(webRoot, relative);
                        if (file.isFile()) {
                            byte[] data = java.nio.file.Files.readAllBytes(file.toPath());
                            fileAttachments.add(new EmailService.Attachment(
                                    att.getFileName(), att.getFileType(), data));
                        }
                    } catch (Exception ignored) {
                        // Skip an unreadable attachment; the name is still listed above.
                    }
                }
            }
        }

        body.append("\r\nWe will get back to you after our team reviews your feedback.\r\n\r\n")
            .append("Thank you for helping us improve SmartParking.\r\n\r\n")
            .append("SmartParking");

        String subject = "SmartParking - Feedback #" + feedback.getCaseId() + " received";
        return EMAIL_SERVICE.sendPlainTextWithAttachments(feedback.getCustomerDisplayEmail(), subject,
                body.toString(), fileAttachments);
    }

    /**
     * Sends an email to the customer confirming their feedback has been
     * received by staff and is now being processed.
     */
    public static boolean sendFeedbackProcessing(dto.SupportCase feedback) {
        if (feedback == null) return false;
        String subject = "SmartParking - Feedback #" + feedback.getCaseId() + " is being processed";
        String body = "Hello " + safe(feedback.getCustomerDisplayName()) + ",\r\n\r\n"
                + "We have received your feedback #" + feedback.getCaseId()
                + " and our team is now working on it.\r\n\r\n"
                + "We will get back to you with the outcome as soon as possible.\r\n\r\n"
                + "Thank you for helping us improve SmartParking.\r\n\r\n"
                + "SmartParking";
        return send(feedback.getCustomerDisplayEmail(), subject, body);
    }

    /**
     * Sends the resolution email to the customer (Confirmed or Rejected),
     * including the manager's reply and encouraging further feedback.
     */
    public static boolean sendFeedbackResolution(dto.SupportCase feedback, String decision, String reply) {
        if (feedback == null) return false;
        boolean confirmed = "Confirmed".equalsIgnoreCase(decision) || "RESOLVED".equalsIgnoreCase(decision);
        String subject = "SmartParking - Feedback #" + feedback.getCaseId()
                + (confirmed ? " confirmed" : " review result");
        StringBuilder body = new StringBuilder();
        body.append("Hello ").append(safe(feedback.getCustomerDisplayName())).append(",\r\n\r\n");
        if (confirmed) {
            body.append("Good news - after review, your feedback #").append(feedback.getCaseId())
                .append(" has been confirmed and we are acting on it.\r\n\r\n");
        } else {
            body.append("Thank you for your feedback #").append(feedback.getCaseId())
                .append(". After careful review, the issue you reported could not be confirmed this time.\r\n\r\n")
                .append("Your feedback still helps us improve our service, and we really appreciate it.\r\n\r\n");
        }
        body.append("Our reply:\r\n")
            .append(safe(reply)).append("\r\n\r\n")
            .append("Please keep sending us feedback - every suggestion helps us serve you better.\r\n\r\n")
            .append("SmartParking");
        return send(feedback.getCustomerDisplayEmail(), subject, body.toString());
    }

    /**
     * Sends an official account deactivation notice email to a staff member.
     */
    public static boolean sendStaffAccountRemovalHtml(String recipient, String name, String reason) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Employee Account Deactivation Notice",
                noticeHtml("#d92d20", "Employee Account Deactivation Notice", name,
                        "<p>This notification is to inform you that your SmartParking staff account has been deactivated and removed by the administration team.</p>",
                        calloutBox("#fef3f2", "#fecdca", "#b42318", "Reason for account removal:",
                                "<div style=\"color:#475467;line-height:1.5\">" + html(reason) + "</div>"),
                        "If you have questions regarding this action or believe it occurred in error, please reach out directly to the system administrators.",
                        "SmartParking System Administration"));
    }

    /**
     * Sends an official account suspension/lock notice email to a staff member.
     */
    public static boolean sendStaffAccountLockHtml(String recipient, String name, String reason) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Employee Account Access Suspended",
                noticeHtml("#b54708", "Employee Account Access Suspended", name,
                        "<p>This notification is to inform you that your SmartParking staff account access has been temporarily suspended by the administration team.</p>",
                        calloutBox("#fffaeb", "#fedf89", "#b54708", "Reason for account suspension:",
                                "<div style=\"color:#475467;line-height:1.5\">" + html(reason) + "</div>"),
                        "While your account is suspended, you will not be able to log in or access the system. Please reach out to your manager or system administration for assistance.",
                        "SmartParking System Administration"));
    }

    /** Sends a password reset OTP email to a staff member. */
    public static boolean sendPasswordResetOtp(String recipient, String name, String otp) {
        return EMAIL_SERVICE.sendOtpEmail(recipient, name, otp);
    }

    /** Sends a password reset OTP to a <strong>customer</strong> account. */
    public static boolean sendCustomerPasswordResetOtp(String recipient, String name, String otp) {
        return EMAIL_SERVICE.sendCustomerOtpEmail(recipient, name, otp);
    }

    /** Sends a registration OTP verification email to a customer. */
    public static boolean sendCustomerRegisterOtp(String recipient, String name, String otp) {
        return EMAIL_SERVICE.sendCustomerRegisterOtp(recipient, name, otp);
    }

    /** Sends an email change OTP verification email to a customer. */
    public static boolean sendCustomerEmailChangeOtp(String recipient, String name, String otp) {
        return EMAIL_SERVICE.sendCustomerEmailChangeOtp(recipient, name, otp);
    }

    /** Sends a verification code before exposing customer booking tracking data. */
    public static boolean sendBookingTrackOtp(String recipient, String name, String otp) {
        String subject = "SmartParking - Booking lookup code";
        String body = "Hello " + safe(HelperUtils.blank(name) ? "there" : name) + ",\r\n\r\n"
                + "Use this verification code to view your SmartParking bookings:\r\n\r\n"
                + otp + "\r\n\r\n"
                + "This code expires in 5 minutes. Do not share it with anyone.\r\n\r\n"
                + "SmartParking";
        return send(recipient, subject, body);
    }

    /** Sends demo bank-transfer instructions for a guest booking debt. */
    public static boolean sendGuestDebtPaymentRequest(dto.OverstayDebt debt) {
        if (!DebtPaymentInstructions.isEligible(debt)) return false;
        try {
            String amountText = formatVnd(debt.getAmount());
            String reference = DebtPaymentInstructions.reference(debt);
            byte[] qrBytes = QrCodePng.generate(DebtPaymentInstructions.qrPayload(debt), 6, 2);
            String subject = "SmartParking - Payment request for debt #" + debt.getOverstayDebtId();
            String body = "<p>Hello <strong>" + html(debt.getCustomerName()) + "</strong>,</p>"
                    + "<p>Our records show an outstanding parking charge. Please review the details below.</p>"
                    + "<div style=\"background:#fff7ed;border:1px solid #fed7aa;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Reason", DebtPaymentInstructions.reason(debt))
                    + row("Amount", amountText)
                    + row("Payment deadline", formatDateTime(debt.getDueAt()))
                    + row("Bank", DebtPaymentInstructions.BANK_NAME)
                    + row("Account name", DebtPaymentInstructions.ACCOUNT_NAME)
                    + row("Account number", DebtPaymentInstructions.ACCOUNT_NUMBER)
                    + row("Transfer reference", reference)
                    + "</div>"
                    + "<div style=\"text-align:center;margin:22px 0\"><div style=\"font-weight:700;color:#0f766e;margin-bottom:8px\">Payment QR</div>"
                    + "<img src=\"cid:debt-payment-qr\" width=\"190\" height=\"190\" style=\"border:1px solid #dbe5e8;padding:8px;background:#fff;border-radius:10px\" alt=\"Payment QR\" /></div>"
                    + "<p style=\"font-size:13px;color:#667085\">If you believe this request is incorrect, contact SmartParking staff and quote " + html(reference) + ".</p>";
            return EMAIL_SERVICE.sendHtmlWithInlinePng(debt.getCustomerEmail(), subject,
                    htmlLayout("#0f8b82", "Outstanding parking debt", body),
                    qrBytes, "debt-payment-qr", "debt-payment-qr.png");
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Guest debt payment request could not be prepared.", exception);
            return false;
        }
    }

    /** Sends the customer a full ticket receipt with an embedded, scannable QR (JPA-compatible). */
    public static boolean sendBookingConfirmation(dto.Booking booking, dao.TicketJpaController.TicketView ticket, long amount) {
        if (booking == null || ticket == null) return false;
        try {
            String slot = !HelperUtils.blank(ticket.getSlotCode())
                    ? ticket.getSlotCode()
                    : (booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "");
            String vehicleType = (booking.getVehicleTypeId() != null && !HelperUtils.blank(booking.getVehicleTypeId().getTypeName()))
                    ? booking.getVehicleTypeId().getTypeName() : "";
            String payment = displayPaymentMethod(booking.getPaymentMethod());
            String amountText = formatVnd(Math.max(0L, amount));
            String useLink = siteBaseUrl() + "/customer/use?code="
                    + urlEncode(ticket.getTicketCode()) + "&key=" + urlEncode(ticket.getClaimToken());
            String ticketCode = HelperUtils.blank(ticket.getTicketCode())
                    ? "#" + ticket.getTicketId() : ticket.getTicketCode();

            byte[] qrBytes = null;
            try {
                qrBytes = QrCodePng.generate(ticket.getQrText(), 6, 2);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Failed to generate QR code PNG bytes for email.", e);
            }

            String qrImageHtml = qrBytes == null ? "" : "<div style=\"text-align:center;margin-bottom:20px\">"
                    + "<div style=\"font-size:14px;font-weight:700;color:#0f8b82;margin-bottom:8px\">Scan QR at Gate</div>"
                    + "<img src=\"cid:ticket-qr\" width=\"180\" height=\"180\" style=\"border:1px solid #dbe5e8;padding:8px;background:#ffffff;border-radius:10px;display:inline-block\" alt=\"Ticket QR Code\" />"
                    + "</div>";

            String subject = "SmartParking - Ticket #" + ticket.getTicketId() + " confirmed";
            String body = "<p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your booking was completed successfully. Keep this email — scan the QR code below at the entry gate.</p>"
                    + qrImageHtml
                    + "<div style=\"background:#eef9f8;border:1px solid #bfe4e0;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Ticket code", ticketCode)
                    + row("Booking ID", "#" + booking.getBookingId())
                    + row("Customer", booking.getCustomerName())
                    + row("License plate", booking.getLicensePlate())
                    + row("Vehicle type", vehicleType)
                    + row("Parking slot", slot)
                    + row("Arrival", formatDateTime(booking.getTargetTime()))
                    + row("Departure", formatDateTime(booking.getDepartureTime()))
                    + row("Payment", payment + " - " + amountText)
                    + row("Ticket status", ticket.getStatus())
                    + "</div>"
                    + "<div style=\"background:#f8fafc;border:1px dashed #b6c4c9;border-radius:10px;padding:14px 18px;margin:0 0 20px 0\">"
                    + "<div style=\"font-size:13px;font-weight:700;color:#172033;margin-bottom:6px\">Manual check-out code (QR payload)</div>"
                    + "<div style=\"font-family:Consolas,Menlo,monospace;font-size:13px;color:#0f3d5c;word-break:break-all;background:#ffffff;border:1px solid #dbe5e8;border-radius:6px;padding:10px 12px\">" + html(ticket.getQrText()) + "</div>"
                    + "<div style=\"margin-top:6px;font-size:12px;color:#667085\">If you cannot scan your QR, give this code to the staff for manual check-out. Do not share it with anyone.</div>"
                    + "</div>"
                    + "<div style=\"text-align:center;margin:24px 0\"><a href=\"" + html(useLink)
                    + "\" style=\"display:inline-block;background:#0f8b82;color:#ffffff;text-decoration:none;font-weight:700;padding:14px 28px;border-radius:8px\">Use booking</a>"
                    + "<div style=\"margin-top:10px;font-size:12px;color:#667085\">This QR is valid for your entire stay — do not share this email.</div></div>"
                    + "<p style=\"font-size:13px;color:#667085\">Do not share this email. It is the access credential for your ticket.</p>";
            String html = htmlLayout("#0f8b82", "Your parking ticket is ready", body);

            if (qrBytes != null) {
                return EMAIL_SERVICE.sendHtmlWithInlinePng(booking.getCustomerEmail(), subject, html, qrBytes, "ticket-qr", "ticket-qr.png");
            }
            return EMAIL_SERVICE.sendHtml(booking.getCustomerEmail(), subject, html);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Booking confirmation email could not be prepared.", exception);
            return false;
        }
    }

    private static String siteBaseUrl() {
        try {
            String value = JpaFactory.get(SystemConfigJpaController.class).getValue("PUBLIC_SITE_BASE_URL");
            if (!HelperUtils.blank(value)) {
                String trimmed = value.trim();
                while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
                return trimmed;
            }
        } catch (Exception ignored) { /* fallback below */ }
        return "http://localhost:5173";
    }

    private static String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(HelperUtils.blank(value) ? "" : value, "UTF-8");
        } catch (Exception ignored) {
            return "";
        }
    }

    /** Sends a customer booking cancellation and refund details email. */
    public static boolean sendCancellationRefundEmail(dto.Booking booking, BigDecimal refundAmount, double refundPercentage) {
        if (booking == null) return false;
        try {
            String refundPercentText = (int) (refundPercentage * 100) + "%";
            String refundAmtText = formatVnd(refundAmount);
            String slot = booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "";
            String vehicleType = booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getTypeName() : "";

            boolean refundablePayment = refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) > 0;
            String subject = "SmartParking - Booking #" + booking.getBookingId() + " cancellation confirmed";
            String body = "<p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your parking booking has been successfully cancelled at your request. Below are your booking and refund details:</p>"
                    + "<div style=\"background:#fff1f2;border:1px solid #fecdd3;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Booking ID", "#" + booking.getBookingId())
                    + row("License plate", booking.getLicensePlate())
                    + row("Vehicle type", vehicleType)
                    + row("Parking slot", slot)
                    + row("Arrival Window", formatDateTime(booking.getTargetTime()))
                    + row("Payment Method", displayPaymentMethod(booking.getPaymentMethod()))
                    + row("Refund Rate", refundPercentText)
                    + row("Refund Amount", refundAmtText)
                    + "</div>"
                    + "<p style=\"font-weight:bold;color:#9f1239\">Refund information</p>"
                    + (refundablePayment
                        ? "<p style=\"font-size:14px;color:#334155\">Your eligible refund of <b>" + refundAmtText
                          + "</b> has been recorded for review. The refund team will process the credit back to the original payment method.</p>"
                        : "<p style=\"font-size:14px;color:#334155\">No prepaid amount was found for this booking, so no monetary refund is due.</p>")
                    + "<p style=\"font-size:13px;color:#667085\">If you did not request this cancellation or have any questions, please contact our support.</p>";

            return EMAIL_SERVICE.sendHtml(booking.getCustomerEmail(), subject,
                    htmlLayout("#e11d48", "Booking cancellation confirmed", body));
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Cancellation refund email could not be prepared.", exception);
            return false;
        }
    }

    /** Sends a confirmation email after a customer reports an operational issue. */
    public static boolean sendIssueConfirmation(dto.Customer customer, Integer issueId, String issueType) {
        if (customer == null || HelperUtils.blank(customer.getEmail())) return false;
        String subject = "SmartParking - Issue #" + issueId + " received";
        String body = "Hello " + safe(customer.getName()) + ",\r\n\r\n"
                + "We have received your issue #" + issueId
                + " and our staff are looking into it.\r\n\r\n"
                + "Issue type: " + safe(issueType) + "\r\n\r\n"
                + "Our staff will contact you as soon as possible.\r\n\r\n"
                + "SmartParking";
        return send(customer.getEmail(), subject, body);
    }

    /** Sends a staff response notification for a customer issue. */
    public static boolean sendIssueResponse(dto.SupportCase issue, String status) {
        if (issue == null || issue.getCustomer() == null || HelperUtils.blank(issue.getCustomer().getEmail())) {
            return false;
        }
        String subject = "SmartParking - Update on issue #" + issue.getCaseId();
        String body = "Hello " + safe(issue.getCustomer().getName()) + ",\r\n\r\n"
                + "Our staff have updated your issue #" + issue.getCaseId() + ".\r\n"
                + "Status: " + readable(status) + "\r\n"
                + "Staff response: "
                + (HelperUtils.blank(issue.getStaffResponse()) ? "No additional note was provided." : safe(issue.getStaffResponse()))
                + "\r\n\r\nThank you for contacting SmartParking.\r\n\r\nSmartParking";
        return send(issue.getCustomer().getEmail(), subject, body);
    }

    /** Sends an email notification to the disputer (new owner claiming the vehicle) when a dispute starts. */
    public static boolean sendDisputeStartDisputer(String recipient, String disputerName, String licensePlate) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Vehicle Ownership Dispute Initiated",
                noticeHtml("#0f8b82", "Ownership Dispute Initiated", disputerName,
                        "<p>Your ownership dispute and transfer request for the vehicle with license plate <b>" + html(licensePlate) + "</b> has been successfully submitted.</p>",
                        calloutBox("#f0fdfa", "#ccfbf1", "#0f766e", "Current Status:",
                                "<p style=\"margin:0;color:#475467;line-height:1.5\">The dispute is currently <b>Pending Manager Review</b>. We are verifying the registration documents you provided. You will receive another notification email as soon as the manager makes a decision.</p>"),
                        null, "SmartParking Administration"));
    }

    /** Sends an email notification to the original owner when a dispute starts. */
    public static boolean sendDisputeStartOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Vehicle Ownership Dispute Filed Notification",
                noticeHtml("#e11d48", "Ownership Dispute Filed", originalOwnerName,
                        "<p>This is to inform you that another customer has filed an ownership dispute for the vehicle with license plate <b>" + html(licensePlate) + "</b> currently registered to your account.</p>",
                        calloutBox("#fff1f2", "#fecdd3", "#9f1239", "What is happening:",
                                "<p style=\"margin:0;color:#475467;line-height:1.5\">A manager is currently reviewing the ownership documents provided by the disputing party. No changes have been made to your account yet, and your active bookings or passes remain unaffected during the review process.</p>"),
                        "If you have any questions or wish to provide proof of ownership, please contact our support team immediately.",
                        "SmartParking Administration"));
    }

    /** Sends an email notification to the disputer when a dispute is rejected. */
    public static boolean sendDisputeSettleRejectedDisputer(String recipient, String disputerName, String licensePlate, String note) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Vehicle Ownership Dispute Rejected",
                noticeHtml("#d92d20", "Dispute Request Rejected", disputerName,
                        "<p>We regret to inform you that your ownership dispute and transfer request for license plate <b>" + html(licensePlate) + "</b> has been <b>rejected</b> by the manager after reviewing the submitted details.</p>",
                        calloutBox("#fff1f2", "#fecdd3", "#b42318", "Manager Notes:",
                                "<p style=\"margin:0;color:#475467;line-height:1.5\">" + (HelperUtils.blank(note) ? "No additional details were provided." : html(note)) + "</p>"),
                        "If you believe this decision was made in error, you may resubmit the dispute with additional valid documentation.",
                        "SmartParking Administration"));
    }

    /** Sends an email notification to the original owner when a dispute is rejected. */
    public static boolean sendDisputeSettleRejectedOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Vehicle Ownership Dispute Resolved",
                noticeHtml("#0f8b82", "Ownership Dispute Resolved", originalOwnerName,
                        "<p>Great news! The ownership dispute filed by another customer for your vehicle with license plate <b>" + html(licensePlate) + "</b> has been <b>rejected</b> by our manager.</p>",
                        calloutBox("#eef9f8", "#bfe4e0", "#0a6e68", "Resolution Details:",
                                "<p style=\"margin:0;color:#334155;line-height:1.5\">Your ownership of vehicle <b>" + html(licensePlate) + "</b> remains fully intact. Your active bookings and monthly passes are unchanged.</p>"),
                        null, "SmartParking Administration"));
    }

    public static boolean sendVehicleTransferOldOwner(String recipient, String name, String licensePlate) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Vehicle Ownership Transfer Notice",
                noticeHtml("#d92d20", "Vehicle Ownership Transfer Notice", name,
                        "<p>This is to inform you that the ownership of the vehicle with license plate <b>" + html(licensePlate) + "</b> has been transferred to another customer account following a dispute/proof verification review.</p>",
                        calloutBox("#fff1f2", "#fecdd3", "#b42318", "Impact on your account:",
                                "<ul style=\"margin:0;padding-left:20px;color:#475467;line-height:1.5\">"
                                        + "<li>This vehicle is no longer registered under your account.</li>"
                                        + "<li>Any active or pending monthly passes associated with this license plate have been cancelled.</li>"
                                        + "<li>Any active or pending bookings for this license plate have been cancelled.</li>"
                                        + "</ul>"),
                        "If you believe this transfer was made in error or have any questions, please contact our support team immediately.",
                        "SmartParking Administration"));
    }

    /** Sends an email notification to the new owner of a vehicle whose ownership transfer request has been approved. */
    public static boolean sendVehicleTransferNewOwner(String recipient, String name, String licensePlate) {
        if (HelperUtils.blank(recipient)) return false;
        return EMAIL_SERVICE.sendHtml(recipient,
                "SmartParking - Vehicle Ownership Transfer Approved",
                noticeHtml("#0f8b82", "Ownership Transfer Approved", name,
                        "<p>Great news! Your vehicle ownership dispute and transfer request for license plate <b>" + html(licensePlate) + "</b> has been reviewed and <b>approved</b> by our manager.</p>",
                        calloutBox("#eef9f8", "#bfe4e0", "#0a6e68", "Transfer Details:",
                                "<ul style=\"margin:0;padding-left:20px;color:#334155;line-height:1.5\">"
                                        + "<li>Vehicle with plate <b>" + html(licensePlate) + "</b> is now successfully registered to your account.</li>"
                                        + "<li>Any of your pending monthly passes or bookings for this plate have been activated.</li>"
                                        + "</ul>"),
                        "You can now view this vehicle and manage your monthly passes directly from your Customer Dashboard.",
                        "SmartParking Administration"));
    }

    private static boolean send(String recipient, String subject, String body) {
        return EMAIL_SERVICE.sendPlainText(recipient, subject, body);
    }

    private static String htmlLayout(String headerColor, String subtitle, String bodyHtml) {
        return "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:" + headerColor + ";color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">" + subtitle + "</div></div>"
                + "<div style=\"padding:26px 28px\">" + bodyHtml + "</div></div></body></html>";
    }

    private static String calloutBox(String bg, String border, String titleColor, String title, String contentHtml) {
        return "<div style=\"background:" + bg + ";border:1px solid " + border + ";border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:" + titleColor + ";font-weight:700;margin-bottom:6px\">" + title + "</div>"
                + contentHtml + "</div>";
    }

    private static String noticeHtml(String headerColor, String subtitle, String recipientName,
            String introHtml, String boxHtml, String footerNote, String signature) {
        String footer = footerNote == null ? "" : "<p style=\"font-size:13px;color:#667085\">" + footerNote + "</p>";
        return htmlLayout(headerColor, subtitle,
                "<p>Hello <strong>" + html(recipientName) + "</strong>,</p>"
                        + introHtml + boxHtml + footer
                        + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">" + signature + "</div>");
    }

    private static String formatVnd(Number amount) {
        return NumberFormat.getCurrencyInstance(new Locale("vi", "VN")).format(amount);
    }

    private static String formatDateTime(Date value) {
        return value == null ? "" : new SimpleDateFormat("dd/MM/yyyy HH:mm").format(value);
    }

    private static String row(String label, String value) {
        return "<div style=\"display:flex;padding:6px 0;border-bottom:1px solid #d7ece9\">"
                + "<span style=\"width:145px;color:#667085\">" + html(label) + "</span>"
                + "<strong style=\"flex:1\">" + html(value) + "</strong></div>";
    }

    private static String html(String value) {
        return HelperUtils.escapeHtml(safe(value));
    }

    private static String readable(String value) {
        if (HelperUtils.blank(value)) return "Updated";
        String normalized = safe(value).replace('_', ' ').replace('-', ' ');
        return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }

    private static String displayPaymentMethod(String value) {
        String normalized = safe(value).trim().replace(' ', '_').replace('-', '_');
        if ("VNPAY".equalsIgnoreCase(normalized) || "VNPAY_SANDBOX".equalsIgnoreCase(normalized)) {
            return "VNPay";
        }
        return HelperUtils.blank(value) ? "Cash" : safe(value).replace('_', ' ');
    }

    private static String safe(String value) {
        return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
    }
}
