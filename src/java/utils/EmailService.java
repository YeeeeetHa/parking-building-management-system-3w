package utils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.activation.DataHandler;
import javax.mail.Authenticator;
import javax.mail.Message;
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
 * Compact SMTP email delivery service with automatic environment/properties configuration,
 * cached JavaMail Session, and local mock fallback when credentials are absent.
 */
public final class EmailService {
    private static final Logger LOGGER = Logger.getLogger(EmailService.class.getName());
    public static final EmailService DEFAULT = new EmailService();

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String fromEmail;
    private final String fromName;
    private final boolean mock;
    private final Session session;

    public static final class Attachment {
        final String fileName;
        final String mimeType;
        final byte[] data;
        final String contentId;

        public Attachment(String fileName, String mimeType, byte[] data) {
            this(fileName, mimeType, data, null);
        }

        public Attachment(String fileName, String mimeType, byte[] data, String contentId) {
            this.fileName = fileName;
            this.mimeType = mimeType;
            this.data = data;
            this.contentId = contentId;
        }
    }

    public EmailService() {
        Properties fileProps = new Properties();
        try (InputStream in = EmailService.class.getClassLoader().getResourceAsStream("smartparking.properties")) {
            if (in != null) fileProps.load(in);
        } catch (Exception ignored) { }

        this.host = setting(fileProps, "SMARTPARKING_SMTP_HOST", "smtp.gmail.com");
        this.port = intSetting(fileProps, "SMARTPARKING_SMTP_PORT", 587);
        this.username = setting(fileProps, "SMARTPARKING_SMTP_USERNAME", "");
        this.password = setting(fileProps, "SMARTPARKING_SMTP_APP_PASSWORD",
                setting(fileProps, "SMARTPARKING_SMTP_PASSWORD", ""));
        this.fromEmail = setting(fileProps, "SMARTPARKING_SMTP_FROM_EMAIL", username);
        this.fromName = setting(fileProps, "SMARTPARKING_SMTP_FROM_NAME", "SmartParking");
        boolean ssl = boolSetting(fileProps, "SMARTPARKING_SMTP_SSL", port == 465);
        boolean startTls = boolSetting(fileProps, "SMARTPARKING_SMTP_STARTTLS", !ssl);
        boolean explicitMock = boolSetting(fileProps, "SMARTPARKING_SMTP_USE_MOCK", false);
        boolean missingCreds = HelperUtils.blank(username) || HelperUtils.blank(password);
        this.mock = explicitMock || missingCreds;

        if (missingCreds && !explicitMock) {
            LOGGER.warning("[SmartParking SMTP] Gmail credentials not configured; mock console mode enabled.");
        }

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", String.valueOf(port));
        props.put("mail.smtp.starttls.enable", String.valueOf(startTls));
        props.put("mail.smtp.starttls.required", String.valueOf(startTls));
        props.put("mail.smtp.ssl.enable", String.valueOf(ssl));
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        this.session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });
    }

    public boolean sendPlainText(String to, String subject, String body) {
        return send(to, subject, body, false, null, null);
    }

    public boolean sendHtml(String to, String subject, String htmlBody) {
        return send(to, subject, htmlBody, true, null, null);
    }

    public boolean sendOtpHtml(String to, String subject, String htmlBody, String otpCode) {
        return send(to, subject, htmlBody, true, otpCode, null);
    }

    public boolean sendHtmlWithInlinePng(String to, String subject, String htmlBody,
            byte[] pngBytes, String contentId, String fileName) {
        if (pngBytes == null || pngBytes.length == 0 || HelperUtils.blank(contentId)) return false;
        return send(to, subject, htmlBody, true, null,
                Collections.singletonList(new Attachment(fileName, "image/png", pngBytes, contentId)));
    }

    public boolean sendPlainTextWithAttachments(String to, String subject, String body, List<Attachment> attachments) {
        return send(to, subject, body, false, null, attachments);
    }

    public boolean send(String to, String subject, String body, boolean isHtml,
            String otpCode, List<Attachment> attachments) {
        if (!validEmail(to) || HelperUtils.blank(subject) || body == null) {
            LOGGER.warning("SMTP email rejected because recipient or content is invalid.");
            return false;
        }
        if (mock) {
            if (otpCode != null) {
                LOGGER.info("[SmartParking SMTP - MOCK] OTP for " + to + ": " + otpCode);
                System.out.println("[SmartParking SMTP - MOCK] OTP for " + to + " is: " + otpCode);
            } else {
                LOGGER.info("Mock SMTP email accepted for " + to);
            }
            return true;
        }
        if (HelperUtils.blank(host) || port <= 0 || HelperUtils.blank(username)
                || HelperUtils.blank(password) || HelperUtils.blank(fromEmail)) {
            LOGGER.warning("SMTP email was not sent: SMTP credentials are not configured.");
            return false;
        }

        try {
            MimeMessage msg = new MimeMessage(session);
            msg.setFrom(new InternetAddress(fromEmail, fromName, StandardCharsets.UTF_8.name()));
            msg.setRecipient(Message.RecipientType.TO, new InternetAddress(to, true));
            msg.setSubject(sanitizeLine(subject), StandardCharsets.UTF_8.name());
            msg.setSentDate(new Date());

            if (attachments == null || attachments.isEmpty()) {
                if (isHtml) msg.setContent(body, "text/html; charset=utf-8");
                else msg.setText(body, StandardCharsets.UTF_8.name());
            } else {
                boolean hasInline = attachments.stream().anyMatch(a -> a != null && !HelperUtils.blank(a.contentId));
                Multipart mp = hasInline ? new MimeMultipart("related") : new MimeMultipart();
                MimeBodyPart mainPart = new MimeBodyPart();
                if (isHtml) mainPart.setContent(body, "text/html; charset=UTF-8");
                else mainPart.setText(body, StandardCharsets.UTF_8.name());
                mp.addBodyPart(mainPart);

                for (Attachment att : attachments) {
                    if (att == null || att.data == null || att.data.length == 0) continue;
                    MimeBodyPart part = new MimeBodyPart();
                    String mime = HelperUtils.blank(att.mimeType) ? "application/octet-stream" : att.mimeType;
                    part.setDataHandler(new DataHandler(new ByteArrayDataSource(att.data, mime)));
                    part.setFileName(HelperUtils.blank(att.fileName) ? "attachment" : sanitizeLine(att.fileName));
                    if (!HelperUtils.blank(att.contentId)) {
                        part.setHeader("Content-ID", "<" + sanitizeLine(att.contentId).replaceAll("[^A-Za-z0-9._-]", "") + ">");
                        part.setDisposition(MimeBodyPart.INLINE);
                    }
                    mp.addBodyPart(part);
                }
                msg.setContent(mp);
            }
            Transport.send(msg);
            return true;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "SMTP email delivery failed: " + e.getMessage(), e);
            return false;
        }
    }

    private static boolean validEmail(String value) {
        if (HelperUtils.blank(value) || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) return false;
        try {
            new InternetAddress(value, true).validate();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String sanitizeLine(String value) {
        return value == null ? "" : value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String setting(Properties props, String key, String fallback) {
        String val = System.getProperty(key);
        if (HelperUtils.blank(val)) val = System.getenv(key);
        if (HelperUtils.blank(val) && props != null) val = props.getProperty(key);
        return HelperUtils.blank(val) ? fallback : val.trim();
    }

    private static int intSetting(Properties props, String key, int fallback) {
        try {
            int v = Integer.parseInt(setting(props, key, String.valueOf(fallback)));
            return v > 0 && v <= 65535 ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean boolSetting(Properties props, String key, boolean fallback) {
        String v = setting(props, key, String.valueOf(fallback));
        if ("true".equalsIgnoreCase(v) || "1".equals(v) || "yes".equalsIgnoreCase(v)) return true;
        if ("false".equalsIgnoreCase(v) || "0".equals(v) || "no".equalsIgnoreCase(v)) return false;
        return fallback;
    }
}
