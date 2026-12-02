package com.parking_service.parking_service.common.mail;

import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.feedback.CaseAttachment;
import com.parking_service.parking_service.feedback.SupportCase;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

/**
 * Unified Thymeleaf + JavaMailSender service supporting synchronous OTP sends (with mock fallback)
 * and {@code @Async} Virtual Thread dispatch for feedback and staff status notices.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final SpringTemplateEngine templateEngine;
    private final AppProperties appProperties;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public record AttachmentData(String fileName, String mimeType, byte[] bytes) {
    }

    /* ── Synchronous OTP Emails ──────────────────────────────────── */

    public boolean sendStaffResetOtp(String recipient, String name, String otp) {
        return sendOtp(
                recipient,
                name,
                otp,
                "SmartParking - Password reset code",
                "Password reset verification",
                "A password reset was requested for your SmartParking staff account. Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.",
                "reset");
    }

    public boolean sendCustomerResetOtp(String recipient, String name, String otp) {
        return sendOtp(
                recipient,
                name,
                otp,
                "SmartParking - Password reset code",
                "Password reset verification",
                "A password reset was requested for your SmartParking customer account. Use the verification code below to continue. This code expires in <strong>5 minutes</strong>.",
                "reset");
    }

    public boolean sendCustomerRegisterOtp(String recipient, String name, String otp) {
        return sendOtp(
                recipient,
                name,
                otp,
                "SmartParking - Account verification code",
                "Account verification",
                "Use the verification code below to complete creating your SmartParking customer account. This code expires in <strong>5 minutes</strong>.",
                "registration");
    }

    public boolean sendCustomerEmailChangeOtp(String recipient, String name, String otp) {
        return sendOtp(
                recipient,
                name,
                otp,
                "SmartParking - Email change verification code",
                "Email change verification",
                "Use the verification code below to complete changing your SmartParking account email. This code expires in <strong>5 minutes</strong>.",
                "change");
    }

    /* ── Async Staff Notices ─────────────────────────────────────── */

    @Async("virtualThreadExecutor")
    public void sendStaffRemovalNoticeAsync(String recipient, String name, String reason) {
        if (recipient == null || recipient.isBlank()) {
            return;
        }
        Context ctx = new Context();
        ctx.setVariable("headerColor", "#d92d20");
        ctx.setVariable("subtitle", "Employee Account Deactivation Notice");
        ctx.setVariable("name", safe(name));
        ctx.setVariable("introHtml",
                "<p>This notification is to inform you that your SmartParking staff account has been deactivated and removed by the administration team.</p>");
        ctx.setVariable("boxBg", "#fff1f2");
        ctx.setVariable("boxBorder", "#fecdd3");
        ctx.setVariable("boxTitleColor", "#b42318");
        ctx.setVariable("boxTitle", "Reason for account removal:");
        ctx.setVariable("reason", safe(reason));
        ctx.setVariable("footerText",
                "If you have questions regarding this action or believe it occurred in error, please reach out directly to the system administrators.");

        String html = templateEngine.process("mail/notice", ctx);
        sendEmail(recipient, "SmartParking - Employee Account Deactivation Notice", html, true, null, List.of());
    }

    @Async("virtualThreadExecutor")
    public void sendStaffLockNoticeAsync(String recipient, String name, String reason) {
        if (recipient == null || recipient.isBlank()) {
            return;
        }
        Context ctx = new Context();
        ctx.setVariable("headerColor", "#b54708");
        ctx.setVariable("subtitle", "Employee Account Access Suspended");
        ctx.setVariable("name", safe(name));
        ctx.setVariable("introHtml",
                "<p>This notification is to inform you that your SmartParking staff account access has been temporarily suspended by the administration team.</p>");
        ctx.setVariable("boxBg", "#fffaeb");
        ctx.setVariable("boxBorder", "#fedf89");
        ctx.setVariable("boxTitleColor", "#b54708");
        ctx.setVariable("boxTitle", "Reason for account suspension:");
        ctx.setVariable("reason", safe(reason));
        ctx.setVariable("footerText",
                "While your account is suspended, you will not be able to log in or access the system. Please reach out to your manager or system administration for assistance.");

        String html = templateEngine.process("mail/notice", ctx);
        sendEmail(recipient, "SmartParking - Employee Account Access Suspended", html, true, null, List.of());
    }

    /* ── Async Feedback Emails ───────────────────────────────────── */

    @Async("virtualThreadExecutor")
    public void sendFeedbackConfirmationAsync(SupportCase feedback, List<CaseAttachment> attachments) {
        String recipient = feedback.getCustomerDisplayEmail();
        if (recipient == null || recipient.isBlank()) {
            return;
        }
        StringBuilder attText = new StringBuilder();
        List<AttachmentData> files = new ArrayList<>();
        Path uploadRoot = Path.of(appProperties.getStorage().getUploadDir()).toAbsolutePath().normalize();

        if (attachments != null && !attachments.isEmpty()) {
            attText.append("\r\n- Attachments:");
            for (CaseAttachment att : attachments) {
                long kb = (att.getFileSizeBytes() == null ? 0L : att.getFileSizeBytes()) / 1024;
                attText.append("\r\n    * ").append(safe(att.getFileName())).append(" (").append(kb).append(" KB)");
                try {
                    String rel = att.getFilePath() == null ? "" : att.getFilePath().replaceFirst("^/+", "");
                    if (rel.startsWith("uploads/")) {
                        rel = rel.substring("uploads/".length());
                    }
                    Path filePath = uploadRoot.resolve(rel).normalize();
                    if (filePath.startsWith(uploadRoot) && Files.isRegularFile(filePath)) {
                        files.add(new AttachmentData(
                                att.getFileName(),
                                att.getFileType(),
                                Files.readAllBytes(filePath)));
                    }
                } catch (Exception ignored) {
                }
            }
        }

        String id = String.valueOf(feedback.getCaseId());
        Context ctx = new Context();
        ctx.setVariable("name", safe(feedback.getCustomerDisplayName()));
        ctx.setVariable("id", id);
        ctx.setVariable("type", safe(feedback.getCaseType()));
        ctx.setVariable("content", safe(feedback.getContent()));
        ctx.setVariable("attachmentsText", attText.toString());

        String textBody = templateEngine.process("mail/feedback-confirm.txt", ctx);
        sendEmail(recipient, "SmartParking - Feedback #" + id + " received", textBody, false, null, files);
    }

    @Async("virtualThreadExecutor")
    public void sendFeedbackProcessingAsync(SupportCase feedback) {
        String recipient = feedback.getCustomerDisplayEmail();
        if (recipient == null || recipient.isBlank()) {
            return;
        }
        String id = String.valueOf(feedback.getCaseId());
        Context ctx = new Context();
        ctx.setVariable("name", safe(feedback.getCustomerDisplayName()));
        ctx.setVariable("id", id);
        String textBody = templateEngine.process("mail/feedback-processing.txt", ctx);
        sendEmail(recipient, "SmartParking - Feedback #" + id + " is being processed", textBody, false, null, List.of());
    }

    @Async("virtualThreadExecutor")
    public void sendFeedbackResolutionAsync(SupportCase feedback, String decision, String reply) {
        String recipient = feedback.getCustomerDisplayEmail();
        if (recipient == null || recipient.isBlank()) {
            return;
        }
        boolean confirmed = "Confirmed".equalsIgnoreCase(decision) || "RESOLVED".equalsIgnoreCase(decision);
        String id = String.valueOf(feedback.getCaseId());
        String subject = confirmed
                ? "SmartParking - Feedback #" + id + " confirmed"
                : "SmartParking - Feedback #" + id + " review result";
        String intro = confirmed
                ? "Good news - after review, your feedback #" + id + " has been confirmed and we are acting on it."
                : "Thank you for your feedback #" + id + ". After careful review, the issue you reported could not be confirmed this time.\r\n\r\nYour feedback still helps us improve our service, and we really appreciate it.";

        Context ctx = new Context();
        ctx.setVariable("name", safe(feedback.getCustomerDisplayName()));
        ctx.setVariable("intro", intro);
        ctx.setVariable("reply", safe(reply));
        String textBody = templateEngine.process("mail/feedback-resolved.txt", ctx);
        sendEmail(recipient, subject, textBody, false, null, List.of());
    }

    /* ── Internal Delivery & Mock Fallback ───────────────────────── */

    private boolean sendOtp(
            String recipient,
            String name,
            String otp,
            String subject,
            String subtitle,
            String introHtml,
            String actionNoun) {
        Context ctx = new Context();
        ctx.setVariable("headerColor", "#0f8b82");
        ctx.setVariable("subtitle", subtitle);
        ctx.setVariable("name", name == null || name.isBlank() ? "there" : safe(name));
        ctx.setVariable("introHtml", introHtml);
        ctx.setVariable("otp", safe(otp));
        ctx.setVariable("actionNoun", actionNoun);
        String html = templateEngine.process("mail/otp", ctx);
        return sendEmail(recipient, subject, html, true, safe(otp), List.of());
    }

    private boolean sendEmail(
            String to,
            String subject,
            String body,
            boolean isHtml,
            String otpCodeForMockLog,
            List<AttachmentData> attachments) {
        if (to == null || to.isBlank() || subject == null || subject.isBlank() || body == null) {
            log.warn("Email rejected because recipient or content is invalid.");
            return false;
        }

        boolean missingCredentials = mailUsername == null || mailUsername.isBlank()
                || mailPassword == null || mailPassword.isBlank();
        boolean mockMode = appProperties.getMail().isMock() || missingCredentials;

        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (mockMode || sender == null) {
            if (missingCredentials && !appProperties.getMail().isMock()) {
                log.warn("[SmartParking SMTP - MOCK FALLBACK] SMARTPARKING_SMTP_USERNAME or SMARTPARKING_SMTP_APP_PASSWORD is empty — no real email was sent. Set them in backend/.env or your Run Configuration.");
            }
            if (otpCodeForMockLog != null) {
                log.info("[SmartParking SMTP - MOCK] OTP for {} is: {}", to, otpCodeForMockLog);
            } else {
                log.info("[SmartParking SMTP - MOCK] Email '{}' accepted for {}", subject, to);
            }
            return true;
        }

        try {
            MimeMessage msg = sender.createMimeMessage();
            boolean multipart = attachments != null && !attachments.isEmpty();
            MimeMessageHelper helper = new MimeMessageHelper(msg, multipart, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(
                    mailUsername,
                    appProperties.getMail().getFromName(),
                    StandardCharsets.UTF_8.name()));
            helper.setTo(to.trim());
            helper.setSubject(subject.replace('\r', ' ').replace('\n', ' ').trim());
            helper.setText(body, isHtml);

            if (multipart) {
                for (AttachmentData att : attachments) {
                    if (att != null && att.bytes() != null && att.bytes().length > 0) {
                        String fileName = att.fileName() == null || att.fileName().isBlank()
                                ? "attachment"
                                : att.fileName().replace('\r', ' ').replace('\n', ' ').trim();
                        String mime = att.mimeType() == null || att.mimeType().isBlank()
                                ? "application/octet-stream"
                                : att.mimeType();
                        helper.addAttachment(fileName, new ByteArrayResource(att.bytes()), mime);
                    }
                }
            }
            sender.send(msg);
            log.info("[SmartParking SMTP] Email '{}' delivered to {} via {}", subject, to, mailUsername);
            return true;
        } catch (Exception ex) {
            log.error("SMTP email delivery failed for {}: {}", to, ex.getMessage(), ex);
            return false;
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
    }
}
