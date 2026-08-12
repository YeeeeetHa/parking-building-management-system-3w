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

    /** Sends the staff response for a JPA customer feedback submission. */
    public static boolean sendFeedbackResponse(dto.Feedback feedback, String status, String staffNote) {
        if (feedback == null) return false;
        String subject = "SmartParking - Response to feedback #" + feedback.getFeedbackId();
        String body = "Hello " + safe(feedback.getCustomerName()) + ",\r\n\r\n"
                + "Our staff has reviewed your feedback #" + feedback.getFeedbackId() + ".\r\n"
                + "Issue type: " + safe(feedback.getFeedbackType()) + "\r\n"
                + "License plate: " + safe(feedback.getLicensePlate()) + "\r\n"
                + "Your message: " + safe(feedback.getContent()) + "\r\n"
                + "Status: " + readable(status) + "\r\n"
                + "Staff response: " + (blank(staffNote) ? "No additional note was provided." : safe(staffNote))
                + "\r\n\r\nThank you for contacting SmartParking.\r\n\r\nSmartParking";
        return send(feedback.getEmail(), subject, body);
    }

    /**
     * Sends an immediate confirmation email after a customer submits feedback,
     * letting them know staff have received it and are looking into it.
     */
    public static boolean sendFeedbackConfirmation(dto.Feedback feedback) {
        if (feedback == null) return false;
        String subject = "SmartParking - Feedback #" + feedback.getFeedbackId() + " received";
        String body = "Hello " + safe(feedback.getCustomerName()) + ",\r\n\r\n"
                + "We have received your feedback #" + feedback.getFeedbackId()
                + " and our staff are looking into it.\r\n\r\n"
                + "Issue type: " + safe(feedback.getFeedbackType()) + "\r\n"
                + "License plate: " + safe(feedback.getLicensePlate()) + "\r\n"
                + "Your message: " + safe(feedback.getContent()) + "\r\n"
                + "Severity: " + safe(feedback.getSeverity()) + "\r\n\r\n"
                + "Our staff will review your report and send you the result as soon as possible.\r\n\r\n"
                + "Thank you for helping us improve SmartParking.\r\n\r\n"
                + "SmartParking";
        return send(feedback.getEmail(), subject, body);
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

    /**
     * Sends the customer a full ticket receipt with an embedded, scannable QR (JPA-compatible).
     */
    public static boolean sendBookingConfirmation(dto.Booking booking, dao.TicketJpaController.TicketView ticket, long amount) {
        if (booking == null || ticket == null) return false;
        try {
            String contentId = "smartparking-ticket-qr";
            byte[] qrPng = QrCodePng.generate(ticket.getQrText(), 7, 4);
            String slot = !blank(ticket.getSlotCode()) ? ticket.getSlotCode() : (booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "");
            String vehicleType = (booking.getVehicleTypeId() != null && !blank(booking.getVehicleTypeId().getTypeName()))
                    ? booking.getVehicleTypeId().getTypeName() : "";
            String payment = safe(booking.getPaymentMethod());
            String amountText = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"))
                    .format(Math.max(0L, amount));

            String subject = "SmartParking - Ticket #" + ticket.getTicketId() + " confirmed";
            String html = "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                    + "<div style=\"max-width:600px;margin:24px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                    + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\"><div style=\"font-size:24px;font-weight:700\">SmartParking</div>"
                    + "<div style=\"margin-top:5px;opacity:.9\">Your parking ticket is ready</div></div>"
                    + "<div style=\"padding:26px 28px\"><p>Hello " + html(booking.getCustomerName()) + ",</p>"
                    + "<p>Your booking was completed successfully. Please keep this email and present the QR code at the parking entrance.</p>"
                    + "<div style=\"background:#eef9f8;border:1px solid #bfe4e0;border-radius:10px;padding:18px;margin:20px 0\">"
                    + row("Ticket ID", "#" + ticket.getTicketId())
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
                    + "<div style=\"text-align:center;margin:24px 0\"><img src=\"cid:" + contentId
                    + "\" width=\"315\" height=\"315\" alt=\"SmartParking ticket QR code\" style=\"max-width:100%;height:auto\">"
                    + "<div style=\"font-weight:700;margin-top:10px\">Scan this QR at the parking gate</div></div>"
                    + "<p style=\"font-size:12px;color:#667085;word-break:break-all\">QR data: "
                    + html(ticket.getQrText()) + "</p>"
                    + "<p style=\"font-size:13px;color:#667085\">Do not share this QR code. It is the access credential for your ticket.</p>"
                    + "</div></div></body></html>";

            return EMAIL_SERVICE.sendHtmlWithInlinePng(
                    booking.getCustomerEmail(), subject, html, qrPng, contentId,
                    "smartparking-ticket-" + ticket.getTicketId() + "-qr.png");
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Booking confirmation email could not be prepared.", exception);
            return false;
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
                    + row("Payment Method", safe(booking.getPaymentMethod()))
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

    private static String safe(String value) { return value == null ? "" : value.replace("\r", " ").replace("\n", " "); }
}
