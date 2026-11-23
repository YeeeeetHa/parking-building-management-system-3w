package utils;

import dao.SystemConfigJpaController;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Unified email notification facade that loads all HTML layouts, styles, and
 * message templates from {@code storage/smtp/} on every send.
 */
public final class GmailNotifier {
    private static final Logger LOGGER = Logger.getLogger(GmailNotifier.class.getName());
    private static final EmailService EMAIL = EmailService.DEFAULT;

    private GmailNotifier() { }

    /* ── Feedback & Support Issues ──────────────────────────────────────────── */

    public static boolean sendFeedbackConfirmation(dto.SupportCase feedback,
            List<dto.CaseAttachment> attachments, String webRoot) {
        if (feedback == null) return false;
        Properties msgs = loadMessages();
        StringBuilder attText = new StringBuilder();
        List<EmailService.Attachment> files = new ArrayList<>();
        if (attachments != null && !attachments.isEmpty()) {
            attText.append("\r\n- Attachments:");
            for (dto.CaseAttachment att : attachments) {
                long kb = (att.getFileSizeBytes() == null ? 0L : att.getFileSizeBytes()) / 1024;
                attText.append("\r\n    * ").append(safe(att.getFileName())).append(" (").append(kb).append(" KB)");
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
        String id = String.valueOf(feedback.getCaseId());
        String subject = apply(msgs.getProperty("feedback.confirm.subject", ""), "id", id);
        String content = apply(msgs.getProperty("feedback.confirm.body", ""),
                "id", id,
                "type", safe(feedback.getCaseType()),
                "content", safe(feedback.getContent()),
                "attachments", attText.toString());
        String body = renderTemplate("plain_text.txt",
                "name", safe(feedback.getCustomerDisplayName()),
                "bodyText", content);
        return EMAIL.sendPlainTextWithAttachments(feedback.getCustomerDisplayEmail(), subject, body, files);
    }

    public static boolean sendFeedbackProcessing(dto.SupportCase feedback) {
        if (feedback == null) return false;
        Properties msgs = loadMessages();
        String id = String.valueOf(feedback.getCaseId());
        return sendPlainTemplate(feedback.getCustomerDisplayEmail(), feedback.getCustomerDisplayName(),
                apply(msgs.getProperty("feedback.processing.subject", ""), "id", id),
                apply(msgs.getProperty("feedback.processing.body", ""), "id", id));
    }

    public static boolean sendFeedbackResolution(dto.SupportCase feedback, String decision, String reply) {
        if (feedback == null) return false;
        Properties msgs = loadMessages();
        boolean confirmed = "Confirmed".equalsIgnoreCase(decision) || "RESOLVED".equalsIgnoreCase(decision);
        String id = String.valueOf(feedback.getCaseId());
        String keySuffix = confirmed ? "confirmed" : "rejected";
        String intro = apply(msgs.getProperty("feedback.resolved.intro." + keySuffix, ""), "id", id);
        String subject = apply(msgs.getProperty("feedback.resolved.subject." + keySuffix, ""), "id", id);
        String content = apply(msgs.getProperty("feedback.resolved.body", ""),
                "intro", intro, "reply", safe(reply));
        return sendPlainTemplate(feedback.getCustomerDisplayEmail(), feedback.getCustomerDisplayName(), subject, content);
    }

    public static boolean sendIssueConfirmation(dto.Customer customer, Integer issueId, String issueType) {
        if (customer == null || HelperUtils.blank(customer.getEmail())) return false;
        Properties msgs = loadMessages();
        String id = String.valueOf(issueId);
        return sendPlainTemplate(customer.getEmail(), customer.getName(),
                apply(msgs.getProperty("issue.confirm.subject", ""), "id", id),
                apply(msgs.getProperty("issue.confirm.body", ""), "id", id, "type", safe(issueType)));
    }

    public static boolean sendIssueResponse(dto.SupportCase issue, String status) {
        if (issue == null || issue.getCustomer() == null || HelperUtils.blank(issue.getCustomer().getEmail())) {
            return false;
        }
        Properties msgs = loadMessages();
        String id = String.valueOf(issue.getCaseId());
        String resp = HelperUtils.blank(issue.getStaffResponse())
                ? "No additional note was provided." : safe(issue.getStaffResponse());
        return sendPlainTemplate(issue.getCustomer().getEmail(), issue.getCustomer().getName(),
                apply(msgs.getProperty("issue.response.subject", ""), "id", id),
                apply(msgs.getProperty("issue.response.body", ""), "id", id, "status", readable(status), "response", resp));
    }

    /* ── OTP Verification Emails ────────────────────────────────────────────── */

    public static boolean sendPasswordResetOtp(String recipient, String name, String otp) {
        return sendOtpTemplate(recipient, name, otp, "otp.staff_reset");
    }

    public static boolean sendCustomerPasswordResetOtp(String recipient, String name, String otp) {
        return sendOtpTemplate(recipient, name, otp, "otp.customer_reset");
    }

    public static boolean sendCustomerRegisterOtp(String recipient, String name, String otp) {
        return sendOtpTemplate(recipient, name, otp, "otp.register");
    }

    public static boolean sendCustomerEmailChangeOtp(String recipient, String name, String otp) {
        return sendOtpTemplate(recipient, name, otp, "otp.email_change");
    }

    public static boolean sendBookingTrackOtp(String recipient, String name, String otp) {
        Properties msgs = loadMessages();
        return sendPlainTemplate(recipient, HelperUtils.blank(name) ? "there" : name,
                msgs.getProperty("otp.booking_track.subject", ""),
                apply(msgs.getProperty("otp.booking_track.body", ""), "otp", safe(otp)));
    }

    /* ── Booking Confirmation & Cancellation Receipts ───────────────────────── */

    public static boolean sendBookingConfirmation(dto.Booking booking, dao.TicketJpaController.TicketView ticket, long amount) {
        if (booking == null || ticket == null) return false;
        try {
            Properties msgs = loadMessages();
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

            String qrHtml = qrBytes == null ? "" : msgs.getProperty("fragment.qr", "");
            String rowsHtml = buildRows(msgs,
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

            String fullHtml = renderTemplate("booking_confirmation.html",
                    "name", html(booking.getCustomerName()),
                    "qrHtml", qrHtml,
                    "rowsHtml", rowsHtml,
                    "qrText", html(ticket.getQrText()),
                    "useLink", html(useLink));
            String subject = apply(msgs.getProperty("booking.confirm.subject", ""),
                    "id", String.valueOf(ticket.getTicketId()));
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
            Properties msgs = loadMessages();
            String refundAmtText = formatVnd(refundAmount);
            boolean refundable = refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) > 0;
            String rowsHtml = buildRows(msgs,
                    "Booking ID", "#" + booking.getBookingId(),
                    "License plate", booking.getLicensePlate(),
                    "Vehicle type", booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getTypeName() : "",
                    "Parking slot", booking.getSlotId() != null ? booking.getSlotId().getSlotCode() : "",
                    "Arrival Window", formatDateTime(booking.getTargetTime()),
                    "Payment Method", displayPaymentMethod(booking.getPaymentMethod()),
                    "Refund Rate", (int) (refundPercentage * 100) + "%",
                    "Refund Amount", refundAmtText);

            String refundMsg = refundable
                    ? apply(msgs.getProperty("booking.cancel.refundable", ""), "amount", html(refundAmtText))
                    : msgs.getProperty("booking.cancel.non_refundable", "");
            String fullHtml = renderTemplate("booking_cancellation.html",
                    "name", html(booking.getCustomerName()),
                    "rowsHtml", rowsHtml,
                    "refundMessageHtml", refundMsg);
            String subject = apply(msgs.getProperty("booking.cancel.subject", ""),
                    "id", String.valueOf(booking.getBookingId()));
            return EMAIL.sendHtml(booking.getCustomerEmail(), subject, fullHtml);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Cancellation refund email could not be prepared.", e);
            return false;
        }
    }

    /* ── Staff Account & Vehicle Ownership Dispute Notices ──────────────────── */

    public static boolean sendStaffAccountRemovalHtml(String recipient, String name, String reason) {
        return sendNoticeKey(recipient, name, "notice.staff_removal", "reason", html(reason));
    }

    public static boolean sendStaffAccountLockHtml(String recipient, String name, String reason) {
        return sendNoticeKey(recipient, name, "notice.staff_lock", "reason", html(reason));
    }

    public static boolean sendDisputeStartDisputer(String recipient, String disputerName, String licensePlate) {
        return sendNoticeKey(recipient, disputerName, "notice.dispute_start_disputer", "plate", html(licensePlate));
    }

    public static boolean sendDisputeStartOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        return sendNoticeKey(recipient, originalOwnerName, "notice.dispute_start_owner", "plate", html(licensePlate));
    }

    public static boolean sendDisputeSettleRejectedDisputer(String recipient, String disputerName, String licensePlate, String note) {
        String noteText = HelperUtils.blank(note) ? "No additional details were provided." : html(note);
        return sendNoticeKey(recipient, disputerName, "notice.dispute_rejected_disputer",
                "plate", html(licensePlate), "note", noteText);
    }

    public static boolean sendDisputeSettleRejectedOriginalOwner(String recipient, String originalOwnerName, String licensePlate) {
        return sendNoticeKey(recipient, originalOwnerName, "notice.dispute_rejected_owner", "plate", html(licensePlate));
    }

    public static boolean sendVehicleTransferOldOwner(String recipient, String name, String licensePlate) {
        return sendNoticeKey(recipient, name, "notice.transfer_old_owner", "plate", html(licensePlate));
    }

    public static boolean sendVehicleTransferNewOwner(String recipient, String name, String licensePlate) {
        return sendNoticeKey(recipient, name, "notice.transfer_new_owner", "plate", html(licensePlate));
    }

    /* ── Template Engine & Loader (storage/smtp/) ───────────────────────────── */

    private static boolean sendPlainTemplate(String to, String name, String subject, String content) {
        String body = renderTemplate("plain_text.txt", "name", safe(name), "bodyText", content);
        return EMAIL.sendPlainText(to, subject, body);
    }

    private static boolean sendOtpTemplate(String to, String name, String otp, String prefix) {
        Properties msgs = loadMessages();
        String fullHtml = renderTemplate("otp.html",
                "headerColor", msgs.getProperty("theme.teal.header", "#0f8b82"),
                "subtitle", msgs.getProperty(prefix + ".subtitle", ""),
                "name", html(HelperUtils.blank(name) ? "there" : name),
                "introHtml", msgs.getProperty(prefix + ".intro", ""),
                "otp", html(otp),
                "actionNoun", msgs.getProperty(prefix + ".noun", "action"));
        return EMAIL.sendOtpHtml(to, msgs.getProperty(prefix + ".subject", ""), fullHtml, safe(otp));
    }

    private static boolean sendNoticeKey(String to, String name, String prefix, String... vars) {
        if (HelperUtils.blank(to)) return false;
        Properties msgs = loadMessages();
        String theme = msgs.getProperty(prefix + ".theme", "teal");
        String footerText = msgs.getProperty(prefix + ".footer", "");
        String footerHtml = HelperUtils.blank(footerText) ? ""
                : apply(msgs.getProperty("fragment.footer", ""), "text", footerText);
        String fullHtml = renderTemplate("notice.html",
                "headerColor", msgs.getProperty("theme." + theme + ".header", "#0f8b82"),
                "subtitle", msgs.getProperty(prefix + ".subtitle", ""),
                "name", html(name),
                "introHtml", apply(msgs.getProperty(prefix + ".intro", ""), vars),
                "boxBg", msgs.getProperty("theme." + theme + ".bg", "#eef9f8"),
                "boxBorder", msgs.getProperty("theme." + theme + ".border", "#bfe4e0"),
                "boxTitleColor", msgs.getProperty("theme." + theme + ".title", "#0a6e68"),
                "boxTitle", msgs.getProperty(prefix + ".boxTitle", ""),
                "boxContentHtml", apply(msgs.getProperty(prefix + ".boxContent", ""), vars),
                "footerHtml", footerHtml);
        return EMAIL.sendHtml(to, msgs.getProperty(prefix + ".subject", ""), fullHtml);
    }

    private static String buildRows(Properties msgs, String... kv) {
        String rowTpl = msgs.getProperty("fragment.row", "");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            sb.append(apply(rowTpl, "label", html(kv[i]), "value", html(kv[i + 1])));
        }
        return sb.toString();
    }

    private static String renderTemplate(String fileName, String... vars) {
        try {
            File file = resolveSmtpFile(fileName);
            if (file != null && file.isFile()) {
                String raw = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                return apply(raw, vars);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to read SMTP template: " + fileName, e);
        }
        return "";
    }

    private static Properties loadMessages() {
        Properties props = new Properties();
        try {
            File file = resolveSmtpFile("messages.properties");
            if (file != null && file.isFile()) {
                try (InputStream in = new FileInputStream(file);
                     InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to load storage/smtp/messages.properties", e);
        }
        return props;
    }

    private static File resolveSmtpFile(String fileName) {
        String configured = SmartParkingConfig.value("SMARTPARKING_SMTP_TEMPLATE_DIR");
        if (!configured.isEmpty()) {
            File f = new File(configured, fileName);
            if (f.isFile()) return f;
        }
        File cwdFile = new File("storage/smtp", fileName);
        if (cwdFile.isFile()) return cwdFile;
        try {
            URL loc = GmailNotifier.class.getProtectionDomain().getCodeSource().getLocation();
            File dir = new File(loc.toURI());
            for (int i = 0; i < 6 && dir != null; i++, dir = dir.getParentFile()) {
                File candidate = new File(dir, "storage/smtp/" + fileName);
                if (candidate.isFile()) return candidate;
            }
        } catch (Exception ignored) { }
        return cwdFile;
    }

    private static String apply(String template, String... kv) {
        if (template == null) return "";
        String res = template;
        for (int i = 0; i + 1 < kv.length; i += 2) {
            res = res.replace("{{" + kv[i] + "}}", kv[i + 1] == null ? "" : kv[i + 1]);
        }
        return res;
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
