package utils;

import java.math.BigDecimal;
import java.text.NumberFormat;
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

    public static boolean isRealEmailEnabled() {
        return EMAIL_SERVICE.isRealDeliveryEnabled();
    }

    /** Sends a cancellation email without requiring a legacy Booking DTO. */
    public static boolean sendCancellation(Integer bookingId, String customerName, String customerEmail, String reason) {
        String subject = "SmartParking - Booking request update";
        String body = "Hello " + safe(customerName) + ",\r\n\r\n"
                + "Your parking booking #" + (bookingId == null ? "" : bookingId) + " has been rejected/cancelled.\r\n"
                + "Reason: " + safe(reason) + "\r\n\r\n"
                + "SmartParking";
        return send(customerEmail, subject, body);
    }

    /**
     * Sends an immediate confirmation email after a customer submits feedback,
     * echoing their submitted information and listing any attachments.
     *
     * @param feedback    the submitted feedback
     * @param attachments the saved file attachments (may be null or empty)
     * @return true if the email was delivered
     */
    public static boolean sendFeedbackConfirmation(dto.Feedback feedback,
            java.util.List<dto.FeedbackAttachment> attachments, String webRoot) {
        if (feedback == null) return false;
        StringBuilder body = new StringBuilder();
        body.append("Hello ").append(safe(feedback.getCustomerName())).append(",\r\n\r\n")
            .append("Thank you for your feedback #").append(feedback.getFeedbackId())
            .append(". We have received it and our team will review it shortly.\r\n\r\n")
            .append("Your submitted information:\r\n")
            .append("- Feedback type: ").append(safe(feedback.getFeedbackType())).append("\r\n")
            .append("- Message: ").append(safe(feedback.getContent())).append("\r\n");

        java.util.List<EmailService.Attachment> fileAttachments = new java.util.ArrayList<>();
        if (attachments != null && !attachments.isEmpty()) {
            body.append("- Attachments:\r\n");
            for (dto.FeedbackAttachment att : attachments) {
                long kb = (att.getFileSize() == null ? 0L : att.getFileSize()) / 1024;
                body.append("    * ").append(safe(att.getFileName()))
                    .append(" (").append(kb).append(" KB)\r\n");

                if (webRoot != null && !blank(att.getFilePath())) {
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

        String subject = "SmartParking - Feedback #" + feedback.getFeedbackId() + " received";
        return EMAIL_SERVICE.sendPlainTextWithAttachments(feedback.getEmail(), subject,
                body.toString(), fileAttachments);
    }

    /**
     * Sends an email to the customer confirming their feedback has been
     * received by staff and is now being processed.
     */
    public static boolean sendFeedbackProcessing(dto.Feedback feedback) {
        if (feedback == null) return false;
        String subject = "SmartParking - Feedback #" + feedback.getFeedbackId() + " is being processed";
        String body = "Hello " + safe(feedback.getCustomerName()) + ",\r\n\r\n"
                + "We have received your feedback #" + feedback.getFeedbackId()
                + " and our team is now working on it.\r\n\r\n"
                + "We will get back to you with the outcome as soon as possible.\r\n\r\n"
                + "Thank you for helping us improve SmartParking.\r\n\r\n"
                + "SmartParking";
        return send(feedback.getEmail(), subject, body);
    }

    /**
     * Sends the resolution email to the customer (Confirmed or Rejected),
     * including the manager's reply and encouraging further feedback.
     */
    public static boolean sendFeedbackResolution(dto.Feedback feedback, String decision, String reply) {
        if (feedback == null) return false;
        boolean confirmed = "Confirmed".equalsIgnoreCase(decision);
        String subject = "SmartParking - Feedback #" + feedback.getFeedbackId()
                + (confirmed ? " confirmed" : " review result");
        StringBuilder body = new StringBuilder();
        body.append("Hello ").append(safe(feedback.getCustomerName())).append(",\r\n\r\n");
        if (confirmed) {
            body.append("Good news - after review, your feedback #").append(feedback.getFeedbackId())
                .append(" has been confirmed and we are acting on it.\r\n\r\n");
        } else {
            body.append("Thank you for your feedback #").append(feedback.getFeedbackId())
                .append(". After careful review, the issue you reported could not be confirmed this time.\r\n\r\n")
                .append("Your feedback still helps us improve our service, and we really appreciate it.\r\n\r\n");
        }
        body.append("Our reply:\r\n")
            .append(safe(reply)).append("\r\n\r\n")
            .append("Please keep sending us feedback - every suggestion helps us serve you better.\r\n\r\n")
            .append("SmartParking");
        return send(feedback.getEmail(), subject, body.toString());
    }

    /**
     * Sends an official account deactivation notice email to a staff member.
     *
     * @param recipient the recipient's email address
     * @param name      the recipient's display name
     * @param reason    the stated reason for deactivation
     * @return true if the email was sent successfully
     */
    public static boolean sendStaffAccountRemovalHtml(String recipient, String name, String reason) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Employee Account Deactivation Notice";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#d92d20;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Employee Account Deactivation Notice</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(name) + "</strong>,</p>"
                + "<p>This notification is to inform you that your SmartParking staff account has been deactivated and removed by the administration team.</p>"
                + "<div style=\"background:#fef3f2;border:1px solid #fecdca;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#b42318;font-weight:700;margin-bottom:6px\">Reason for account removal:</div>"
                + "<div style=\"color:#475467;line-height:1.5\">" + html(reason) + "</div>"
                + "</div>"
                + "<p style=\"font-size:13px;color:#667085\">If you have questions regarding this action or believe it occurred in error, please reach out directly to the system administrators.</p>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking System Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    /**
     * Sends an official account suspension/lock notice email to a staff member.
     *
     * @param recipient the recipient's email address
     * @param name      the recipient's display name
     * @param reason    the stated reason for account lock
     * @return true if the email was sent successfully
     */
    public static boolean sendStaffAccountLockHtml(String recipient, String name, String reason) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Employee Account Access Suspended";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#b54708;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Employee Account Access Suspended</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(name) + "</strong>,</p>"
                + "<p>This notification is to inform you that your SmartParking staff account access has been temporarily suspended by the administration team.</p>"
                + "<div style=\"background:#fffaeb;border:1px solid #fedf89;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#b54708;font-weight:700;margin-bottom:6px\">Reason for account suspension:</div>"
                + "<div style=\"color:#475467;line-height:1.5\">" + html(reason) + "</div>"
                + "</div>"
                + "<p style=\"font-size:13px;color:#667085\">While your account is suspended, you will not be able to log in or access the system. Please reach out to your manager or system administration for assistance.</p>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking System Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    /**
     * Sends a password reset OTP email to a staff member.
     *
     * @param recipient the recipient's email address
     * @param name      the recipient's display name
     * @param otp       the one-time password code
     * @return true if the email was sent successfully
     */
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
        String body = "Hello " + safe(blank(name) ? "there" : name) + ",\r\n\r\n"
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
            String amountText = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"))
                    .format(debt.getAmount());
            String reference = DebtPaymentInstructions.reference(debt);
            byte[] qrBytes = QrCodePng.generate(DebtPaymentInstructions.qrPayload(debt), 6, 2);
            String subject = "SmartParking - Payment request for debt #" + debt.getOverstayDebtId();
            String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                    + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                    + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                    + "<div style=\"margin-top:5px;opacity:.9\">Outstanding parking debt</div></div>"
                    + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(debt.getCustomerName()) + "</strong>,</p>"
                    + "<p>Our records show an outstanding parking charge. Please review the details below.</p>"
                    + "<div style=\"background:#fff7ed;border:1px solid #fed7aa;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Reason", DebtPaymentInstructions.reason(debt))
                    + row("Amount", amountText)
                    + row("Payment deadline", debt.getDueAt() == null ? "" : new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(debt.getDueAt()))
                    + row("Bank", DebtPaymentInstructions.BANK_NAME)
                    + row("Account name", DebtPaymentInstructions.ACCOUNT_NAME)
                    + row("Account number", DebtPaymentInstructions.ACCOUNT_NUMBER)
                    + row("Transfer reference", reference)
                    + "</div>"
                    + "<div style=\"text-align:center;margin:22px 0\"><div style=\"font-weight:700;color:#0f766e;margin-bottom:8px\">Payment QR</div>"
                    + "<img src=\"cid:debt-payment-qr\" width=\"190\" height=\"190\" style=\"border:1px solid #dbe5e8;padding:8px;background:#fff;border-radius:10px\" alt=\"Payment QR\" /></div>"
                    + "<p style=\"font-size:13px;color:#667085\">If you believe this request is incorrect, contact SmartParking staff and quote " + html(reference) + ".</p>"
                    + "</div></div></body></html>";
            return EMAIL_SERVICE.sendHtmlWithInlinePng(debt.getCustomerEmail(), subject, html,
                    qrBytes, "debt-payment-qr", "debt-payment-qr.png");
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Guest debt payment request could not be prepared.", exception);
            return false;
        }
    }

    /**
     * Sends the customer a full ticket receipt with an embedded, scannable QR (JPA-compatible).
     */
    public static boolean sendBookingConfirmation(dto.Booking booking, dao.TicketJpaController.TicketView ticket, long amount) {
        if (booking == null || ticket == null) return false;
        try {
            String slot = !blank(ticket.getSlotCode()) ? ticket.getSlotCode() : (booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "");
            String vehicleType = (booking.getVehicleTypeId() != null && !blank(booking.getVehicleTypeId().getTypeName()))
                    ? booking.getVehicleTypeId().getTypeName() : "";
            String payment = displayPaymentMethod(booking.getPaymentMethod());
            String amountText = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"))
                    .format(Math.max(0L, amount));
            String useLink = siteBaseUrl() + "/customer/use?code="
                    + urlEncode(ticket.getTicketCode()) + "&key=" + urlEncode(ticket.getClaimToken());
            String ticketCode = blank(ticket.getTicketCode()) ? "#" + ticket.getTicketId() : ticket.getTicketCode();

            byte[] qrBytes = null;
            try {
                qrBytes = utils.QrCodePng.generate(ticket.getQrText(), 6, 2);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Failed to generate QR code PNG bytes for email.", e);
            }

            String qrImageHtml = "";
            if (qrBytes != null) {
                qrImageHtml = "<div style=\"text-align:center;margin-bottom:20px\">"
                        + "<div style=\"font-size:14px;font-weight:700;color:#0f8b82;margin-bottom:8px\">Scan QR at Gate</div>"
                        + "<img src=\"cid:ticket-qr\" width=\"180\" height=\"180\" style=\"border:1px solid #dbe5e8;padding:8px;background:#ffffff;border-radius:10px;display:inline-block\" alt=\"Ticket QR Code\" />"
                        + "</div>";
            }

            String subject = "SmartParking - Ticket #" + ticket.getTicketId() + " confirmed";
            String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                    + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                    + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                    + "<div style=\"margin-top:5px;opacity:.9\">Your parking ticket is ready</div></div>"
                    + "<div style=\"padding:26px 28px\"><p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your booking was completed successfully. Keep this email — scan the QR code below at the entry gate.</p>"
                    + qrImageHtml
                    + "<div style=\"background:#eef9f8;border:1px solid #bfe4e0;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Ticket code", ticketCode)
                    + row("Booking ID", "#" + booking.getBookingId())
                    + row("Customer", booking.getCustomerName())
                    + row("License plate", booking.getLicensePlate())
                    + row("Vehicle type", vehicleType)
                    + row("Parking slot", slot)
                    + row("Arrival", booking.getTargetTime() != null ? new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(booking.getTargetTime()) : "")
                    + row("Departure", booking.getDepartureTime() != null ? new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(booking.getDepartureTime()) : "")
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
                    + "<p style=\"font-size:13px;color:#667085\">Do not share this email. It is the access credential for your ticket.</p>"
                    + "</div></div></body></html>";

            if (qrBytes != null) {
                return EMAIL_SERVICE.sendHtmlWithInlinePng(booking.getCustomerEmail(), subject, html, qrBytes, "ticket-qr", "ticket-qr.png");
            } else {
                return EMAIL_SERVICE.sendHtml(booking.getCustomerEmail(), subject, html);
            }
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Booking confirmation email could not be prepared.", exception);
            return false;
        }
    }

    private static String siteBaseUrl() {
        try {
            String value = JpaFactory.getSystemConfigController().getValue("PUBLIC_SITE_BASE_URL");
            if (!blank(value)) {
                String trimmed = value.trim();
                while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
                return trimmed;
            }
        } catch (Exception ignored) { /* fallback below */ }
        return "http://localhost:5173";
    }

    private static String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(blank(value) ? "" : value, "UTF-8");
        } catch (Exception ignored) {
            return "";
        }
    }

    /**
     * Sends a customer booking cancellation and refund details email.
     */
    public static boolean sendCancellationRefundEmail(dto.Booking booking, BigDecimal refundAmount, double refundPercentage) {
        if (booking == null) return false;
        try {
            String refundPercentText = (int) (refundPercentage * 100) + "%";
            String refundAmtText = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"))
                    .format(refundAmount);
            String slot = booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "";
            String vehicleType = booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getTypeName() : "";

            boolean refundablePayment = refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) > 0;
            String subject = "SmartParking - Booking #" + booking.getBookingId() + " cancellation confirmed";
            String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                    + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                    + "<div style=\"background:#e11d48;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                    + "<div style=\"margin-top:5px;opacity:.9\">Booking cancellation confirmed</div></div>"
                    + "<div style=\"padding:26px 28px\"><p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your parking booking has been successfully cancelled at your request. Below are your booking and refund details:</p>"
                    + "<div style=\"background:#fff1f2;border:1px solid #fecdd3;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Booking ID", "#" + booking.getBookingId())
                    + row("License plate", booking.getLicensePlate())
                    + row("Vehicle type", vehicleType)
                    + row("Parking slot", slot)
                    + row("Arrival Window", booking.getTargetTime() != null ? new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(booking.getTargetTime()) : "")
                    + row("Payment Method", displayPaymentMethod(booking.getPaymentMethod()))
                    + row("Refund Rate", refundPercentText)
                    + row("Refund Amount", refundAmtText)
                    + "</div>"
                    + "<p style=\"font-weight:bold;color:#9f1239\">Refund information</p>"
                    + (refundablePayment
                        ? "<p style=\"font-size:14px;color:#334155\">Your eligible refund of <b>" + refundAmtText
                          + "</b> has been recorded for review. The refund team will process the credit back to the original payment method.</p>"
                        : "<p style=\"font-size:14px;color:#334155\">No prepaid amount was found for this booking, so no monetary refund is due.</p>")
                    + "<p style=\"font-size:13px;color:#667085\">If you did not request this cancellation or have any questions, please contact our support.</p>"
                    + "</div></div></body></html>";

            return EMAIL_SERVICE.sendHtml(booking.getCustomerEmail(), subject, html);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Cancellation refund email could not be prepared.", exception);
            return false;
        }
    }

    /** Sends a booking update email without requiring a legacy Booking DTO. */
    public static boolean sendBookingEdited(Integer bookingId, String customerName, String customerEmail,
            String slotCode, String areaCode, String licensePlate, String targetTime, String departureTime,
            String reason) {
        String subject = "SmartParking - Your booking has been updated";
        String body = "Hello " + safe(customerName) + ",\r\n\r\n"
                + "Your parking booking #" + (bookingId == null ? "" : bookingId) + " has been updated.\r\n"
                + "New slot: " + safe(slotCode) + " (" + safe(areaCode) + ")\r\n"
                + "License plate: " + safe(licensePlate) + "\r\n"
                + "Arrival: " + safe(targetTime) + "\r\n"
                + "Departure: " + safe(departureTime) + "\r\n"
                + "Reason: " + safe(reason) + "\r\n\r\n"
                + "SmartParking";
        return send(customerEmail, subject, body);
    }

    /**
     * Sends a confirmation email after a customer reports an operational issue.
     *
     * @param customer the reporting customer
     * @param issueId  the generated issue identifier
     * @param issueType the issue type value
     * @return true when the email was delivered to Gmail's SMTP server
     */
    public static boolean sendIssueConfirmation(dto.Customer customer, Integer issueId, String issueType) {
        if (customer == null || blank(customer.getEmail())) return false;
        String subject = "SmartParking - Issue #" + issueId + " received";
        String body = "Hello " + safe(customer.getName()) + ",\r\n\r\n"
                + "We have received your issue #" + issueId
                + " and our staff are looking into it.\r\n\r\n"
                + "Issue type: " + safe(issueType) + "\r\n\r\n"
                + "Our staff will contact you as soon as possible.\r\n\r\n"
                + "SmartParking";
        return send(customer.getEmail(), subject, body);
    }

    /**
     * Sends a staff response notification for a customer issue.
     *
     * @param issue  the updated issue
     * @param status the new status
     * @return true when the email was delivered to Gmail's SMTP server
     */
    public static boolean sendIssueResponse(dto.Customerissue issue, String status) {
        if (issue == null || issue.getCustomer() == null || blank(issue.getCustomer().getEmail())) {
            return false;
        }
        String subject = "SmartParking - Update on issue #" + issue.getCustomerIssueId();
        String body = "Hello " + safe(issue.getCustomer().getName()) + ",\r\n\r\n"
                + "Our staff have updated your issue #" + issue.getCustomerIssueId() + ".\r\n"
                + "Status: " + readable(status) + "\r\n"
                + "Staff response: "
                + (blank(issue.getStaffResponse()) ? "No additional note was provided." : safe(issue.getStaffResponse()))
                + "\r\n\r\nThank you for contacting SmartParking.\r\n\r\nSmartParking";
        return send(issue.getCustomer().getEmail(), subject, body);
    }

    /**
     * Sends an email via Gmail's SMTP over SSL. Credentials are read from the
     * environment variables {@code SMARTPARKING_SMTP_USERNAME} and
     * {@code SMARTPARKING_SMTP_APP_PASSWORD}. If either is missing or the
     * recipient address is invalid, the send is silently skipped.
     *
     * @param recipient the recipient's email address
     * @param subject   the email subject line
     * @param body      the plain-text email body
     * @return true if the email was delivered to Gmail's SMTP server
     */
    /**
     * Sends an email notification to the old owner of a vehicle whose ownership
     * has been transferred to another user.
     *
     * @param recipient the old owner's email address
     * @param name      the old owner's name
     * @param licensePlate the license plate of the vehicle
     * @return true if sent successfully
     */
    /**
     * Sends an email notification to the disputer (new owner claiming the vehicle) when a dispute starts.
     */
    public static boolean sendDisputeStartDisputer(String recipient, String disputerName, String licensePlate) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Vehicle Ownership Dispute Initiated";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Ownership Dispute Initiated</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(disputerName) + "</strong>,</p>"
                + "<p>Your ownership dispute and transfer request for the vehicle with license plate <b>" + html(licensePlate) + "</b> has been successfully submitted.</p>"
                + "<div style=\"background:#f0fdfa;border:1px solid #ccfbf1;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#0f766e;font-weight:700;margin-bottom:6px\">Current Status:</div>"
                + "<p style=\"margin:0;color:#475467;line-height:1.5\">The dispute is currently <b>Pending Manager Review</b>. We are verifying the registration documents you provided. You will receive another notification email as soon as the manager makes a decision.</p>"
                + "</div>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    /**
     * Sends an email notification to the original owner when a dispute starts.
     */
    public static boolean sendDisputeStartOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Vehicle Ownership Dispute Filed Notification";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#e11d48;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Ownership Dispute Filed</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(originalOwnerName) + "</strong>,</p>"
                + "<p>This is to inform you that another customer has filed an ownership dispute for the vehicle with license plate <b>" + html(licensePlate) + "</b> currently registered to your account.</p>"
                + "<div style=\"background:#fff1f2;border:1px solid #fecdd3;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#9f1239;font-weight:700;margin-bottom:6px\">What is happening:</div>"
                + "<p style=\"margin:0;color:#475467;line-height:1.5\">A manager is currently reviewing the ownership documents provided by the disputing party. No changes have been made to your account yet, and your active bookings or passes remain unaffected during the review process.</p>"
                + "</div>"
                + "<p style=\"font-size:13px;color:#667085\">If you have any questions or wish to provide proof of ownership, please contact our support team immediately.</p>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    /**
     * Sends an email notification to the disputer when a dispute is rejected.
     */
    public static boolean sendDisputeSettleRejectedDisputer(String recipient, String disputerName, String licensePlate, String note) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Vehicle Ownership Dispute Rejected";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#d92d20;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Dispute Request Rejected</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(disputerName) + "</strong>,</p>"
                + "<p>We regret to inform you that your ownership dispute and transfer request for license plate <b>" + html(licensePlate) + "</b> has been <b>rejected</b> by the manager after reviewing the submitted details.</p>"
                + "<div style=\"background:#fff1f2;border:1px solid #fecdd3;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#b42318;font-weight:700;margin-bottom:6px\">Manager Notes:</div>"
                + "<p style=\"margin:0;color:#475467;line-height:1.5\">" + (blank(note) ? "No additional details were provided." : html(note)) + "</p>"
                + "</div>"
                + "<p style=\"font-size:13px;color:#667085\">If you believe this decision was made in error, you may resubmit the dispute with additional valid documentation.</p>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    /**
     * Sends an email notification to the original owner when a dispute is rejected.
     */
    public static boolean sendDisputeSettleRejectedOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Vehicle Ownership Dispute Resolved";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Ownership Dispute Resolved</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(originalOwnerName) + "</strong>,</p>"
                + "<p>Great news! The ownership dispute filed by another customer for your vehicle with license plate <b>" + html(licensePlate) + "</b> has been <b>rejected</b> by our manager.</p>"
                + "<div style=\"background:#eef9f8;border:1px solid #bfe4e0;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#0a6e68;font-weight:700;margin-bottom:6px\">Resolution Details:</div>"
                + "<p style=\"margin:0;color:#334155;line-height:1.5\">Your ownership of vehicle <b>" + html(licensePlate) + "</b> remains fully intact. Your active bookings and monthly passes are unchanged.</p>"
                + "</div>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    public static boolean sendVehicleTransferOldOwner(String recipient, String name, String licensePlate) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Vehicle Ownership Transfer Notice";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#d92d20;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Vehicle Ownership Transfer Notice</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(name) + "</strong>,</p>"
                + "<p>This is to inform you that the ownership of the vehicle with license plate <b>" + html(licensePlate) + "</b> has been transferred to another customer account following a dispute/proof verification review.</p>"
                + "<div style=\"background:#fff1f2;border:1px solid #fecdd3;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#b42318;font-weight:700;margin-bottom:6px\">Impact on your account:</div>"
                + "<ul style=\"margin:0;padding-left:20px;color:#475467;line-height:1.5\">"
                + "<li>This vehicle is no longer registered under your account.</li>"
                + "<li>Any active or pending monthly passes associated with this license plate have been cancelled.</li>"
                + "<li>Any active or pending bookings for this license plate have been cancelled.</li>"
                + "</ul>"
                + "</div>"
                + "<p style=\"font-size:13px;color:#667085\">If you believe this transfer was made in error or have any questions, please contact our support team immediately.</p>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    /**
     * Sends an email notification to the new owner of a vehicle whose ownership
     * transfer request has been approved.
     *
     * @param recipient the new owner's email address
     * @param name      the new owner's name
     * @param licensePlate the license plate of the vehicle
     * @return true if sent successfully
     */
    public static boolean sendVehicleTransferNewOwner(String recipient, String name, String licensePlate) {
        if (blank(recipient)) return false;
        String subject = "SmartParking - Vehicle Ownership Transfer Approved";
        String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:5px;opacity:.9\">Ownership Transfer Approved</div></div>"
                + "<div style=\"padding:26px 28px\"><p>Hello <strong>" + html(name) + "</strong>,</p>"
                + "<p>Great news! Your vehicle ownership dispute and transfer request for license plate <b>" + html(licensePlate) + "</b> has been reviewed and <b>approved</b> by our manager.</p>"
                + "<div style=\"background:#eef9f8;border:1px solid #bfe4e0;border-radius:10px;padding:16px;margin:20px 0\">"
                + "<div style=\"color:#0a6e68;font-weight:700;margin-bottom:6px\">Transfer Details:</div>"
                + "<ul style=\"margin:0;padding-left:20px;color:#334155;line-height:1.5\">"
                + "<li>Vehicle with plate <b>" + html(licensePlate) + "</b> is now successfully registered to your account.</li>"
                + "<li>Any of your pending monthly passes or bookings for this plate have been activated.</li>"
                + "</ul>"
                + "</div>"
                + "<p style=\"font-size:13px;color:#667085\">You can now view this vehicle and manage your monthly passes directly from your Customer Dashboard.</p>"
                + "<div style=\"margin-top:24px;font-size:13px;color:#98a2b3\">SmartParking Administration</div>"
                + "</div></div></body></html>";
        return EMAIL_SERVICE.sendHtml(recipient, subject, html);
    }

    private static boolean send(String recipient, String subject, String body) {
        return EMAIL_SERVICE.sendPlainText(recipient, subject, body);
    }

    private static String row(String label, String value) {
        return "<div style=\"display:flex;padding:6px 0;border-bottom:1px solid #d7ece9\">"
                + "<span style=\"width:145px;color:#667085\">" + html(label) + "</span>"
                + "<strong style=\"flex:1\">" + html(value) + "</strong></div>";
    }

    private static String html(String value) {
        return safe(value).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String readable(String value) {
        if (blank(value)) return "Updated";
        String normalized = safe(value).replace('_', ' ').replace('-', ' ');
        return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }

    private static String displayPaymentMethod(String value) {
        String normalized = safe(value).trim().replace(' ', '_').replace('-', '_');
        if ("VNPAY".equalsIgnoreCase(normalized) || "VNPAY_SANDBOX".equalsIgnoreCase(normalized)) {
            return "VNPay";
        }
        return blank(value) ? "Cash" : safe(value).replace('_', ' ');
    }

    private static String safe(String value) { return value == null ? "" : value.replace("\r", " ").replace("\n", " "); }
}
