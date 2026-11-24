package utils;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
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

    /* ── Feedback ───────────────────────────────────────────────────────────── */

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

    /* ── Staff Account Notice Templates ─────────────────────────────────────── */

    public static boolean sendStaffAccountRemovalHtml(String recipient, String name, String reason) {
        return sendNoticeKey(recipient, name, "notice.staff_removal", "reason", html(reason));
    }

    public static boolean sendStaffAccountLockHtml(String recipient, String name, String reason) {
        return sendNoticeKey(recipient, name, "notice.staff_lock", "reason", html(reason));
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

    private static String html(String value) {
        return HelperUtils.escapeHtml(safe(value));
    }

    private static String safe(String value) {
        return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
    }
}
