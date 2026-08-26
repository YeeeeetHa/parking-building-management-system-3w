package utils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.activation.DataHandler;
import javax.mail.Authenticator;
import javax.mail.BodyPart;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.mail.util.ByteArrayDataSource;

/**
 * Utility service for constructing and delivering SMTP email notifications.
 * Supports plain-text, HTML, and HTML with inline PNG image attachments via STARTTLS or SSL.
 */
public final class EmailService {
    private static final Logger LOGGER = Logger.getLogger(EmailService.class.getName());
    private final SmtpSettings settings;

    /* ── Constructors ────────────────────────────────────────────────────────── */

    /**
     * Constructs the email service with the specified SMTP configuration settings.
     *
     * @param settings SMTP configuration settings
     */
    public EmailService(SmtpSettings settings) {
        if (settings == null) throw new IllegalArgumentException("SMTP settings are required.");
        this.settings = settings;
    }

    public boolean isRealDeliveryEnabled() {
        return !settings.isMock() && settings.isConfigured();
    }

    /* ── Public Email Operations ────────────────────────────────────────────── */

    /**
     * Constructs and sends a styled HTML password reset OTP email to the recipient.
     *
     * <p>The email contains a prominent verification code box, teal branding header,
     * a 5-minute expiration notice, and a security disclaimer - matching the design
     * language of the booking confirmation email.
     *
     * <p>When mock mode is active (no SMTP credentials configured), the OTP is logged
     * directly to the server console so local testing can proceed without live Gmail.
     *
     * @param toEmail     recipient email address
     * @param displayName recipient display name shown in the greeting
     * @param otpCode     generated 6-digit OTP code
     * @return true if delivery or mock acceptance succeeds, false on hard failure
     */
    public boolean sendOtpEmail(String toEmail, String displayName, String otpCode) {
        String name    = blank(displayName) ? "there" : sanitizeLine(displayName);
        String subject = "SmartParking - Password reset code";

        // Build a styled HTML email body for the OTP delivery
        String htmlBody = buildOtpHtml(name, sanitizeLine(otpCode));

        // Validate content and check mock / configuration state before attempting SMTP
        if (!validContent(toEmail, subject, htmlBody)) return false;
        if (mockAcceptedOtp(toEmail, otpCode)) return true;
        if (!configured()) return false;

        // Transmit the OTP as an HTML email via the configured SMTP relay
        Session session = smtpSession(smtpProperties());
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setContent(htmlBody, "text/html; charset=utf-8");
            message.setSentDate(new Date());
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "OTP email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    /**
     * Builds the HTML body for the <strong>staff</strong> password reset OTP email.
     *
     * <p>Renders a teal-branded card containing the recipient greeting, a highlighted
     * verification code box, an expiry notice, and a security disclaimer.
     *
     * @param displayName sanitized recipient display name for the greeting line
     * @param otpCode     the 6-digit OTP code to embed in the code card
     * @return fully formed HTML document string ready for transmission
     */
    private static String buildOtpHtml(String displayName, String otpCode) {
        return buildOtpHtmlWithAccountType(displayName, otpCode, "staff");
    }

    /**
     * Builds the HTML body for the <strong>customer</strong> password reset OTP email.
     *
     * @param displayName sanitized recipient display name for the greeting line
     * @param otpCode     the 6-digit OTP code to embed in the code card
     * @return fully formed HTML document string ready for transmission
     */
    private static String buildCustomerOtpHtml(String displayName, String otpCode) {
        return buildOtpHtmlWithAccountType(displayName, otpCode, "customer");
    }

    /**
     * Builds the shared OTP HTML template, parameterised by account type.
     *
     * @param displayName recipient display name
     * @param otpCode     6-digit OTP code
     * @param accountType "staff" or "customer"
     * @return fully formed HTML document string
     */
    private static String buildOtpHtmlWithAccountType(String displayName, String otpCode, String accountType) {
        String accountLabel = "customer".equals(accountType) ? "customer" : "staff";
        return "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:560px;margin:32px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                // Header banner with teal brand colour
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\">"
                + "<div style=\"font-size:22px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:4px;opacity:.88;font-size:14px\">Password reset verification</div>"
                + "</div>"
                // Body content
                + "<div style=\"padding:28px 28px 24px\">"
                + "<p style=\"margin:0 0 14px\">Hello " + esc(displayName) + ",</p>"
                + "<p style=\"margin:0 0 20px;color:#334155\">A password reset was requested for your SmartParking "
                + accountLabel + " account."
                + " Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.</p>"
                // Highlighted code card
                + "<div style=\"background:#eef9f8;border:1px solid #99d9d4;border-radius:10px;"
                +              "padding:22px 0;text-align:center;margin:0 0 22px\">"
                + "<div style=\"font-size:13px;color:#667085;margin-bottom:8px;letter-spacing:.5px\">VERIFICATION CODE</div>"
                + "<div style=\"font-size:40px;font-weight:700;letter-spacing:10px;color:#0a6e68\">"
                + esc(otpCode)
                + "</div></div>"
                // Expiry + security notices
                + "<p style=\"font-size:13px;color:#667085;margin:0 0 8px\">&#9679; This code is valid for 5 minutes only.</p>"
                + "<p style=\"font-size:13px;color:#667085;margin:0 0 8px\">&#9679; Do not share this code with anyone.</p>"
                + "<p style=\"font-size:13px;color:#667085;margin:0\">&#9679; If you did not request this reset, you can safely ignore this email.</p>"
                + "</div></div>"
                + "</body></html>";
    }

    /**
     * Constructs and sends a styled HTML password reset OTP email for <strong>customer</strong> accounts.
     *
     * @param toEmail     recipient email address
     * @param displayName recipient display name shown in the greeting
     * @param otpCode     generated 6-digit OTP code
     * @return true if delivery or mock acceptance succeeds, false on hard failure
     */
    public boolean sendCustomerOtpEmail(String toEmail, String displayName, String otpCode) {
        String name    = blank(displayName) ? "there" : sanitizeLine(displayName);
        String subject = "SmartParking - Password reset code";

        String htmlBody = buildCustomerOtpHtml(name, sanitizeLine(otpCode));

        if (!validContent(toEmail, subject, htmlBody)) return false;
        if (mockAcceptedOtp(toEmail, otpCode)) return true;
        if (!configured()) return false;

        Session session = smtpSession(smtpProperties());
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setContent(htmlBody, "text/html; charset=utf-8");
            message.setSentDate(new Date());
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "Customer OTP email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    public boolean sendCustomerRegisterOtp(String toEmail, String displayName, String otpCode) {
        String name    = blank(displayName) ? "there" : sanitizeLine(displayName);
        String subject = "SmartParking - Account verification code";
        String htmlBody = buildCustomerRegisterOtpHtml(name, sanitizeLine(otpCode));

        if (!validContent(toEmail, subject, htmlBody)) return false;
        if (mockAcceptedOtp(toEmail, otpCode)) return true;
        if (!configured()) return false;

        Session session = smtpSession(smtpProperties());
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setContent(htmlBody, "text/html; charset=utf-8");
            message.setSentDate(new Date());
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "Customer registration OTP email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    private static String buildCustomerRegisterOtpHtml(String displayName, String otpCode) {
        return "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:560px;margin:32px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\">"
                + "<div style=\"font-size:22px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:4px;opacity:.88;font-size:14px\">Account verification</div>"
                + "</div>"
                + "<div style=\"padding:28px 28px 24px\">"
                + "<p style=\"margin:0 0 14px\">Hello " + esc(displayName) + ",</p>"
                + "<p style=\"margin:0 0 20px;color:#334155\">Use the verification code below to complete creating your SmartParking customer account. This code expires in <strong>5 minutes</strong>.</p>"
                + "<div style=\"background:#eef9f8;border:1px solid #99d9d4;border-radius:10px;padding:22px 0;text-align:center;margin:0 0 22px\">"
                + "<div style=\"font-size:13px;color:#667085;margin-bottom:8px;letter-spacing:.5px\">VERIFICATION CODE</div>"
                + "<div style=\"font-size:40px;font-weight:700;letter-spacing:10px;color:#0a6e68\">"
                + esc(otpCode)
                + "</div></div>"
                + "<p style=\"font-size:13px;color:#667085\">&#9679; This code is valid for 5 minutes only.</p>"
                + "<p style=\"font-size:13px;color:#667085\">&#9679; Do not share this code with anyone.</p>"
                + "<p style=\"font-size:13px;color:#667085\">&#9679; If you did not request this registration, you can safely ignore this email.</p>"
                + "</div></div>"
                + "</body></html>";
    }

    public boolean sendCustomerEmailChangeOtp(String toEmail, String displayName, String otpCode) {
        String name    = blank(displayName) ? "there" : sanitizeLine(displayName);
        String subject = "SmartParking - Email change verification code";
        String htmlBody = buildCustomerEmailChangeOtpHtml(name, sanitizeLine(otpCode));

        if (!validContent(toEmail, subject, htmlBody)) return false;
        if (mockAcceptedOtp(toEmail, otpCode)) return true;
        if (!configured()) return false;

        Session session = smtpSession(smtpProperties());
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setContent(htmlBody, "text/html; charset=utf-8");
            message.setSentDate(new Date());
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "Customer email change OTP email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    private static String buildCustomerEmailChangeOtpHtml(String displayName, String otpCode) {
        return "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:560px;margin:32px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\">"
                + "<div style=\"font-size:22px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:4px;opacity:.88;font-size:14px\">Email change verification</div>"
                + "</div>"
                + "<div style=\"padding:28px 28px 24px\">"
                + "<p style=\"margin:0 0 14px\">Hello " + esc(displayName) + ",</p>"
                + "<p style=\"margin:0 0 20px;color:#334155\">Use the verification code below to complete changing your SmartParking account email. This code expires in <strong>5 minutes</strong>.</p>"
                + "<div style=\"background:#eef9f8;border:1px solid #99d9d4;border-radius:10px;padding:22px 0;text-align:center;margin:0 0 22px\">"
                + "<div style=\"font-size:13px;color:#667085;margin-bottom:8px;letter-spacing:.5px\">VERIFICATION CODE</div>"
                + "<div style=\"font-size:40px;font-weight:700;letter-spacing:10px;color:#0a6e68\">"
                + esc(otpCode)
                + "</div></div>"
                + "<p style=\"font-size:13px;color:#667085\">&#9679; This code is valid for 5 minutes only.</p>"
                + "<p style=\"font-size:13px;color:#667085\">&#9679; Do not share this code with anyone.</p>"
                + "<p style=\"font-size:13px;color:#667085\">&#9679; If you did not request this change, you can safely ignore this email.</p>"
                + "</div></div>"
                + "</body></html>";
    }

    /** Escapes HTML special characters for safe embedding in the email body. */
    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    .replace("\"", "&quot;").replace("'", "&#39;");
    }

    /**
     * Constructs and sends a plain-text email message via SMTP.
     *
     * @param toEmail recipient email address
     * @param subject email subject header
     * @param body    plain-text email body
     * @return true if sent successfully, false on invalid inputs or transmission failure
     */
    public boolean sendPlainText(String toEmail, String subject, String body) {
        if (!validContent(toEmail, subject, body)) return false;
        if (mockAccepted()) return true;
        if (!configured()) return false;
        Session session = smtpSession(smtpProperties());

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setText(body, StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "SMTP email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    /**
     * Constructs and sends an HTML formatted email message via SMTP.
     *
     * @param toEmail  recipient email address
     * @param subject  email subject header
     * @param htmlBody HTML formatted body text
     * @return true if sent successfully, false otherwise
     */
    public boolean sendHtml(String toEmail, String subject, String htmlBody) {
        if (!validContent(toEmail, subject, htmlBody)) return false;
        if (mockAccepted()) return true;
        if (!configured()) return false;
        Session session = smtpSession(smtpProperties());

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setContent(htmlBody, "text/html; charset=utf-8");
            message.setSentDate(new Date());
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "SMTP HTML email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    /**
     * Constructs and sends an HTML email containing an inline PNG image referenced by Content-ID.
     *
     * @param toEmail   recipient email address
     * @param subject   email subject header
     * @param htmlBody  HTML body content referencing the cid
     * @param pngBytes  raw byte content of the PNG image
     * @param contentId Content-ID identifier for image referencing
     * @param fileName  attachment display filename
     * @return true if sent successfully, false on invalid arguments or transmission failure
     */
    public boolean sendHtmlWithInlinePng(String toEmail, String subject, String htmlBody,
            byte[] pngBytes, String contentId, String fileName) {
        if (!validContent(toEmail, subject, htmlBody) || pngBytes == null || pngBytes.length == 0
                || blank(contentId)) {
            return false;
        }
        if (mockAccepted()) return true;
        if (!configured()) return false;

        Properties properties = smtpProperties();
        Session session = smtpSession(properties);
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());

            Multipart related = new MimeMultipart("related");
            BodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(htmlBody, "text/html; charset=UTF-8");
            related.addBodyPart(htmlPart);

            MimeBodyPart imagePart = new MimeBodyPart();
            imagePart.setDataHandler(new DataHandler(new ByteArrayDataSource(pngBytes, "image/png")));
            imagePart.setHeader("Content-ID", "<" + sanitizeContentId(contentId) + ">");
            imagePart.setDisposition(MimeBodyPart.INLINE);
            imagePart.setFileName(blank(fileName) ? "ticket-qr.png" : sanitizeLine(fileName));
            related.addBodyPart(imagePart);
            message.setContent(related);
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "SMTP HTML email could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    /**
     * Constructs and sends a plain-text email with one or more file attachments.
     *
     * @param toEmail     recipient email address
     * @param subject     email subject header
     * @param body        plain-text email body
     * @param attachments attachments to include (may be null or empty)
     * @return true if sent successfully, false otherwise
     */
    public boolean sendPlainTextWithAttachments(String toEmail, String subject, String body,
            java.util.List<Attachment> attachments) {
        if (!validContent(toEmail, subject, body)) return false;
        if (mockAccepted()) return true;
        if (!configured()) return false;

        Session session = smtpSession(smtpProperties());
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());

            Multipart multipart = new MimeMultipart();

            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(body, StandardCharsets.UTF_8.name());
            multipart.addBodyPart(textPart);

            if (attachments != null) {
                for (Attachment attachment : attachments) {
                    if (attachment == null || attachment.data == null || attachment.data.length == 0) continue;
                    String mime = blank(attachment.mimeType) ? "application/octet-stream" : attachment.mimeType;
                    MimeBodyPart attPart = new MimeBodyPart();
                    attPart.setDataHandler(new DataHandler(new ByteArrayDataSource(attachment.data, mime)));
                    attPart.setFileName(blank(attachment.fileName) ? "attachment" : sanitizeLine(attachment.fileName));
                    multipart.addBodyPart(attPart);
                }
            }

            message.setContent(multipart);
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE,
                    "SMTP email with attachments could not be sent: " + safeError(exception), exception);
            return false;
        }
    }

    /** A lightweight file attachment descriptor for multipart emails. */
    public static final class Attachment {
        private final String fileName;
        private final String mimeType;
        private final byte[] data;

        public Attachment(String fileName, String mimeType, byte[] data) {
            this.fileName = fileName;
            this.mimeType = mimeType;
            this.data = data;
        }

        public String getFileName() { return fileName; }
        public String getMimeType() { return mimeType; }
        public byte[] getData() { return data; }
    }

    /* ── Internal Helper Methods ─────────────────────────────────────────────── */

    private boolean validContent(String toEmail, String subject, String body) {
        if (!validEmail(toEmail) || blank(subject) || body == null) {
            LOGGER.warning("SMTP email rejected because its recipient or content is invalid.");
            return false;
        }
        return true;
    }

    /**
     * Returns true and logs the OTP to the server console when mock mode is enabled.
     * This version is only called from sendOtpEmail and includes the recipient and code
     * so that local developers can still copy the OTP without needing a live Gmail account.
     *
     * @param toEmail the intended recipient address (logged for traceability)
     * @param otpCode the generated OTP code to print in the console
     * @return true when mock mode is active
     */
    private boolean mockAcceptedOtp(String toEmail, String otpCode) {
        if (settings.isMock()) {
            LOGGER.info("[SmartParking SMTP - MOCK] OTP email skipped for: " + toEmail
                    + " | Verification code: " + otpCode);
            System.out.println("[SmartParking SMTP - MOCK] OTP for " + toEmail + " is: " + otpCode);
            return true;
        }
        return false;
    }

    private boolean mockAccepted() {
        if (settings.isMock()) {
            // Generic mock acceptance for non-OTP emails (cancellations, booking receipts, etc.)
            LOGGER.info("Mock SMTP email accepted.");
            return true;
        }
        return false;
    }

    private boolean configured() {
        if (!settings.isConfigured()) {
            LOGGER.warning("SMTP email was not sent: SMTP credentials are not configured in the Tomcat JVM.");
            return false;
        }
        return true;
    }

    private Properties smtpProperties() {
        Properties properties = new Properties();
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.host", settings.getHost());
        properties.put("mail.smtp.port", String.valueOf(settings.getPort()));
        properties.put("mail.smtp.starttls.enable", String.valueOf(settings.isStartTls()));
        properties.put("mail.smtp.starttls.required", String.valueOf(settings.isStartTls()));
        properties.put("mail.smtp.ssl.enable", String.valueOf(settings.isSsl()));
        properties.put("mail.smtp.ssl.checkserveridentity", "true");
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");
        return properties;
    }

    private Session smtpSession(Properties properties) {
        return Session.getInstance(properties, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(settings.getUsername(), settings.getPassword());
            }
        });
    }

    private boolean deliver(Session session, MimeMessage message) throws MessagingException {
        Transport transport = null;
        try {
            transport = session.getTransport("smtp");
            transport.connect(settings.getHost(), settings.getPort(),
                    settings.getUsername(), settings.getPassword());
            transport.sendMessage(message, message.getAllRecipients());
            return true;
        } finally {
            if (transport != null && transport.isConnected()) {
                try {
                    transport.close();
                } catch (MessagingException ignored) {
                    // Suppress close exception to preserve primary operation status.
                }
            }
        }
    }

    private static String sanitizeContentId(String value) {
        return sanitizeLine(value).replaceAll("[^A-Za-z0-9._-]", "");
    }

    private static boolean validEmail(String value) {
        if (blank(value) || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) return false;
        try {
            InternetAddress address = new InternetAddress(value, true);
            address.validate();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String sanitizeLine(String value) {
        return value == null ? "" : value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String safeError(Exception exception) {
        String message = exception.getMessage();
        return blank(message) ? exception.getClass().getSimpleName() : sanitizeLine(message);
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}

