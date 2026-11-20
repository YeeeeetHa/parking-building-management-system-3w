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

    @FunctionalInterface
    private interface MessagePopulator {
        void populate(MimeMessage message) throws Exception;
    }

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

    /* ── Public Email Operations ────────────────────────────────────────────── */

    /**
     * Constructs and sends a styled HTML password reset OTP email to the recipient.
     *
     * @param toEmail     recipient email address
     * @param displayName recipient display name shown in the greeting
     * @param otpCode     generated 6-digit OTP code
     * @return true if delivery or mock acceptance succeeds, false on hard failure
     */
    public boolean sendOtpEmail(String toEmail, String displayName, String otpCode) {
        return sendOtp(toEmail, displayName, otpCode,
                "SmartParking - Password reset code",
                "Password reset verification",
                "A password reset was requested for your SmartParking staff account. "
                        + "Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.",
                "reset",
                "OTP email could not be sent");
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
        return sendOtp(toEmail, displayName, otpCode,
                "SmartParking - Password reset code",
                "Password reset verification",
                "A password reset was requested for your SmartParking customer account. "
                        + "Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.",
                "reset",
                "Customer OTP email could not be sent");
    }

    public boolean sendCustomerRegisterOtp(String toEmail, String displayName, String otpCode) {
        return sendOtp(toEmail, displayName, otpCode,
                "SmartParking - Account verification code",
                "Account verification",
                "Use the verification code below to complete creating your SmartParking customer account. This code expires in <strong>5 minutes</strong>.",
                "registration",
                "Customer registration OTP email could not be sent");
    }

    public boolean sendCustomerEmailChangeOtp(String toEmail, String displayName, String otpCode) {
        return sendOtp(toEmail, displayName, otpCode,
                "SmartParking - Email change verification code",
                "Email change verification",
                "Use the verification code below to complete changing your SmartParking account email. This code expires in <strong>5 minutes</strong>.",
                "change",
                "Customer email change OTP email could not be sent");
    }

    private boolean sendOtp(String toEmail, String displayName, String otpCode,
            String subject, String subtitle, String introHtml, String actionNoun, String errorPrefix) {
        String name = HelperUtils.blank(displayName) ? "there" : sanitizeLine(displayName);
        String htmlBody = buildOtpHtml(name, sanitizeLine(otpCode), subtitle, introHtml, actionNoun);
        return sendMessage(toEmail, subject, htmlBody, true, otpCode, errorPrefix,
                message -> message.setContent(htmlBody, "text/html; charset=utf-8"));
    }

    private static String buildOtpHtml(String displayName, String otpCode, String subtitle,
            String introHtml, String actionNoun) {
        return "<!doctype html><html><body style=\"margin:0;background:#f3f6f8;font-family:Arial,sans-serif;color:#172033\">"
                + "<div style=\"max-width:560px;margin:32px auto;background:#fff;border-radius:14px;overflow:hidden;border:1px solid #dbe5e8\">"
                + "<div style=\"background:#0f8b82;color:#fff;padding:24px 28px\">"
                + "<div style=\"font-size:22px;font-weight:700\">SmartParking</div>"
                + "<div style=\"margin-top:4px;opacity:.88;font-size:14px\">" + subtitle + "</div>"
                + "</div>"
                + "<div style=\"padding:28px 28px 24px\">"
                + "<p style=\"margin:0 0 14px\">Hello " + HelperUtils.escapeHtml(displayName) + ",</p>"
                + "<p style=\"margin:0 0 20px;color:#334155\">" + introHtml + "</p>"
                + "<div style=\"background:#eef9f8;border:1px solid #99d9d4;border-radius:10px;"
                + "padding:22px 0;text-align:center;margin:0 0 22px\">"
                + "<div style=\"font-size:13px;color:#667085;margin-bottom:8px;letter-spacing:.5px\">VERIFICATION CODE</div>"
                + "<div style=\"font-size:40px;font-weight:700;letter-spacing:10px;color:#0a6e68\">"
                + HelperUtils.escapeHtml(otpCode)
                + "</div></div>"
                + "<p style=\"font-size:13px;color:#667085;margin:0 0 8px\">&#9679; This code is valid for 5 minutes only.</p>"
                + "<p style=\"font-size:13px;color:#667085;margin:0 0 8px\">&#9679; Do not share this code with anyone.</p>"
                + "<p style=\"font-size:13px;color:#667085;margin:0\">&#9679; If you did not request this "
                + actionNoun + ", you can safely ignore this email.</p>"
                + "</div></div>"
                + "</body></html>";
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
        return sendMessage(toEmail, subject, body, false, null, "SMTP email could not be sent",
                message -> message.setText(body, StandardCharsets.UTF_8.name()));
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
        return sendMessage(toEmail, subject, htmlBody, false, null, "SMTP HTML email could not be sent",
                message -> message.setContent(htmlBody, "text/html; charset=utf-8"));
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
        if (pngBytes == null || pngBytes.length == 0 || HelperUtils.blank(contentId)) {
            return false;
        }
        return sendMessage(toEmail, subject, htmlBody, false, null, "SMTP HTML email could not be sent", message -> {
            Multipart related = new MimeMultipart("related");
            BodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(htmlBody, "text/html; charset=UTF-8");
            related.addBodyPart(htmlPart);

            MimeBodyPart imagePart = new MimeBodyPart();
            imagePart.setDataHandler(new DataHandler(new ByteArrayDataSource(pngBytes, "image/png")));
            imagePart.setHeader("Content-ID", "<" + sanitizeContentId(contentId) + ">");
            imagePart.setDisposition(MimeBodyPart.INLINE);
            imagePart.setFileName(HelperUtils.blank(fileName) ? "ticket-qr.png" : sanitizeLine(fileName));
            related.addBodyPart(imagePart);
            message.setContent(related);
        });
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
        return sendMessage(toEmail, subject, body, false, null,
                "SMTP email with attachments could not be sent", message -> {
            Multipart multipart = new MimeMultipart();

            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(body, StandardCharsets.UTF_8.name());
            multipart.addBodyPart(textPart);

            if (attachments != null) {
                for (Attachment attachment : attachments) {
                    if (attachment == null || attachment.data == null || attachment.data.length == 0) continue;
                    String mime = HelperUtils.blank(attachment.mimeType)
                            ? "application/octet-stream" : attachment.mimeType;
                    MimeBodyPart attPart = new MimeBodyPart();
                    attPart.setDataHandler(new DataHandler(new ByteArrayDataSource(attachment.data, mime)));
                    attPart.setFileName(HelperUtils.blank(attachment.fileName)
                            ? "attachment" : sanitizeLine(attachment.fileName));
                    multipart.addBodyPart(attPart);
                }
            }

            message.setContent(multipart);
        });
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
    }

    /* ── Internal Helper Methods ─────────────────────────────────────────────── */

    private boolean sendMessage(String toEmail, String subject, String contentCheck,
            boolean otpMode, String otpCode, String errorPrefix, MessagePopulator populator) {
        if (!validContent(toEmail, subject, contentCheck)) return false;
        if (otpMode ? mockAcceptedOtp(toEmail, otpCode) : mockAccepted()) return true;
        if (!configured()) return false;

        Session session = smtpSession(smtpProperties());
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(settings.getFromEmail(),
                    settings.getFromName(), StandardCharsets.UTF_8.name()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail, true));
            message.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            message.setSentDate(new Date());
            populator.populate(message);
            return deliver(session, message);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, errorPrefix + ": " + safeError(exception), exception);
            return false;
        }
    }

    private boolean validContent(String toEmail, String subject, String body) {
        if (!validEmail(toEmail) || HelperUtils.blank(subject) || body == null) {
            LOGGER.warning("SMTP email rejected because its recipient or content is invalid.");
            return false;
        }
        return true;
    }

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
        if (HelperUtils.blank(value) || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) return false;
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
        return HelperUtils.blank(message) ? exception.getClass().getSimpleName() : sanitizeLine(message);
    }
}
