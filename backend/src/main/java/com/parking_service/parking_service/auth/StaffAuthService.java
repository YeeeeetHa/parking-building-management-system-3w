package com.parking_service.parking_service.auth;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.security.GoogleIdTokenService;
import com.parking_service.parking_service.common.security.LegacyCompatiblePasswordEncoder;
import com.parking_service.parking_service.common.security.RedisOtpService;
import com.parking_service.parking_service.common.security.RedisRateLimiter;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.staff.Staff;
import com.parking_service.parking_service.staff.StaffRepository;
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff authentication, token rotation, Google Sign-In, and OTP password recovery service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StaffAuthService {

    private static final String OTP_SCOPE = "staff";
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final StaffRepository staffRepository;
    private final AuditLogService auditLogService;
    private final LegacyCompatiblePasswordEncoder passwordEncoder;
    private final RedisSessionService sessionService;
    private final RedisOtpService otpService;
    private final RedisRateLimiter rateLimiter;
    private final GoogleIdTokenService googleIdTokenService;
    private final MailService mailService;
    private final SystemConfigService systemConfigService;
    private final AppProperties appProperties;

    public record StaffLoginResult(String accessToken, String staffId, String name, String role) {
    }

    @Transactional
    public StaffLoginResult login(String name, String password, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait a moment and try again.");
        }
        if (name == null || password == null
                || !InputPatterns.isValidLoginInput(name, 100)
                || !InputPatterns.isValidLoginInput(password, 30)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Input contains invalid characters.");
        }

        List<Staff> candidates = findCandidates(name.trim());
        Staff matched = null;
        for (Staff candidate : candidates) {
            String stored = candidate.getPasswordHash();
            if (stored != null && passwordEncoder.matches(password, stored.trim())) {
                matched = candidate;
                break;
            }
        }

        LocalDateTime now = LocalDateTime.now();
        if (matched != null) {
            if (matched.getLockedUntil() != null && matched.getLockedUntil().isAfter(now)) {
                safeAudit(null, "LOGIN_LOCKED", "Staff", null,
                        "name=" + safeAuditValue(name) + ", status=locked");
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Account temporarily locked due to too many failed attempts. Please try again later.");
            }
            if (!"ACTIVE".equalsIgnoreCase(matched.getStatus())) {
                if ("LOCKED".equalsIgnoreCase(matched.getStatus())) {
                    safeAudit(null, "LOGIN_LOCKED", "Staff", null,
                            "name=" + safeAuditValue(name) + ", status=locked");
                    throw new ApiException(HttpStatus.FORBIDDEN,
                            "Account temporarily locked due to too many failed attempts. Please try again later.");
                }
                safeAudit(null, "LOGIN_BLOCKED", "Staff", null,
                        "name=" + safeAuditValue(name) + ", status=inactive");
                throw new ApiException(HttpStatus.FORBIDDEN, "Account is Inactive");
            }

            if (passwordEncoder.upgradeEncoding(matched.getPasswordHash())) {
                matched.setPasswordHash(passwordEncoder.encode(password));
            }
            matched.setFailedAttempts(0);
            matched.setLockedUntil(null);
            staffRepository.save(matched);

            String accessToken = AuthCookieSupport.generateToken();
            String roleLower = matched.getRole() == null ? "" : matched.getRole().toLowerCase(Locale.ROOT);
            sessionService.saveStaffSession(matched.getStaffId(), matched.getRole(), accessToken);
            safeAudit(matched.getStaffId(), "LOGIN", "Staff",
                    String.valueOf(matched.getStaffId()), "role=" + roleLower);

            return new StaffLoginResult(
                    accessToken,
                    String.valueOf(matched.getStaffId()),
                    ApiResponses.str(matched.getName()),
                    roleLower);
        }

        recordFailedAttempt(name.trim(), now);
        safeAudit(null, "LOGIN_FAILED", "Staff", null, "name=" + safeAuditValue(name));
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> googleConfig() {
        String clientId = googleIdTokenService.configuredClientId();
        return ApiResponses.obj("enabled", !clientId.isEmpty(), "clientId", clientId);
    }

    @Transactional
    public StaffLoginResult googleLogin(String credential) {
        String email;
        try {
            email = googleIdTokenService.verifyAndExtractEmail(credential, null);
        } catch (IllegalStateException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not configured.");
        } catch (SecurityException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Google sign-in could not be verified.");
        }

        Staff staff = staffRepository.findFirstByEmailIgnoreCaseAndStatusIgnoreCase(email, "ACTIVE")
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "This Google email is not linked to an active staff account."));

        String accessToken = AuthCookieSupport.generateToken();
        sessionService.saveStaffSession(staff.getStaffId(), staff.getRole(), accessToken);
        String roleLower = staff.getRole() == null ? "" : staff.getRole().toLowerCase(Locale.ROOT);
        safeAudit(staff.getStaffId(), "LOGIN", "Staff",
                String.valueOf(staff.getStaffId()), "google_login=true;role=" + roleLower);

        return new StaffLoginResult(
                accessToken,
                String.valueOf(staff.getStaffId()),
                ApiResponses.str(staff.getName()),
                ApiResponses.str(staff.getRole()));
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        RedisSessionService.StaffSessionData session = sessionService.getStaffSession(token);
        if (session != null) {
            String detail = session.role() != null ? "role=" + session.role() : null;
            safeAudit(session.staffId(), "LOGOUT", "Staff", String.valueOf(session.staffId()), detail);
        }
        sessionService.invalidateStaffSession(token);
    }

    public Map<String, Object> refresh(String currentToken) {
        if (currentToken == null || currentToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "No session token provided.");
        }
        RedisSessionService.StaffSessionData session = sessionService.getStaffSession(currentToken);
        if (session == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Session expired or invalid.");
        }
        String newToken = AuthCookieSupport.generateToken();
        sessionService.invalidateStaffSession(currentToken);
        sessionService.saveStaffSession(session.staffId(), session.role(), newToken);
        return ApiResponses.obj(
                "access_token", newToken,
                "staff_id", String.valueOf(session.staffId()));
    }

    @Transactional(readOnly = true)
    public void sendForgotPasswordOtp(String name, String email) {
        if (name == null || name.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Username is required.");
        }
        String normEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(normEmail)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid email address.");
        }

        Staff staff = findActiveStaffByNameAndEmail(name.trim(), normEmail);
        if (staff == null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "Account with specified username and email not found.");
        }

        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendStaffResetOtp(normEmail, staff.getName(), otp)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OTP email could not be sent. Check SMTP configuration and try again.");
        }
        otpService.storeOtp(OTP_SCOPE, normEmail, otp);
    }

    public String verifyOtp(String email, String otp) {
        if (email == null || otp == null || email.trim().isEmpty() || otp.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email and OTP are required.");
        }
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (otpService.verifyAndConsumeOtp(OTP_SCOPE, normEmail, otp.trim()) != RedisOtpService.VerifyResult.VALID) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Incorrect or expired OTP. Please try again.");
        }
        String resetToken = UUID.randomUUID().toString().replace("-", "");
        otpService.storeResetToken(OTP_SCOPE, normEmail, resetToken);
        return resetToken;
    }

    @Transactional
    public void resetPassword(String email, String token, String newPassword) {
        if (email == null || token == null || newPassword == null
                || email.trim().isEmpty() || token.trim().isEmpty() || newPassword.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "All fields are required.");
        }
        if (newPassword.trim().length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!otpService.verifyResetToken(OTP_SCOPE, normEmail, token.trim())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid or expired reset token. Please start over.");
        }
        if (isProtectedSuperAdmin(normEmail)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Staff account not found.");
        }

        Staff staff = staffRepository.findFirstByEmailIgnoreCaseAndStatusIgnoreCase(normEmail, "ACTIVE")
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Staff account not found."));

        staff.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        staffRepository.save(staff);
        otpService.invalidateResetToken(OTP_SCOPE, normEmail);
        sessionService.revokeAllStaffSessions(staff.getStaffId());
    }

    public boolean isProtectedSuperAdmin(String email) {
        if (email == null) {
            return false;
        }
        return appProperties.getSecurity().getProtectedSuperAdmins().stream()
                .anyMatch(configured -> configured != null && configured.equalsIgnoreCase(email.trim()));
    }

    private Staff findActiveStaffByNameAndEmail(String name, String email) {
        return staffRepository.findFirstByNameIgnoreCaseAndEmailIgnoreCaseAndStatusIgnoreCase(name, email, "ACTIVE")
                .orElseGet(() -> {
                    String nameNoSpaces = name.replace(" ", "");
                    return staffRepository.findAllByEmailIgnoreCaseAndStatusIgnoreCase(email, "ACTIVE").stream()
                            .filter(s -> s.getName() != null
                                    && s.getName().replace(" ", "").equalsIgnoreCase(nameNoSpaces))
                            .findFirst()
                            .orElse(null);
                });
    }

    private List<Staff> findCandidates(String cleanInput) {
        List<Staff> candidates = staffRepository.findLoginCandidates(cleanInput);
        if (!candidates.isEmpty()) {
            return candidates;
        }
        String phoneDigits = cleanInput.replaceAll("[^0-9+]", "");
        if (!phoneDigits.isEmpty() && !phoneDigits.equals(cleanInput)) {
            candidates = staffRepository.findByPhone(phoneDigits);
            if (!candidates.isEmpty()) {
                return candidates;
            }
        }
        String inputNoSpaces = cleanInput.replace(" ", "");
        return staffRepository.findAllByOrderByStaffIdAsc().stream()
                .filter(s -> s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(inputNoSpaces))
                .toList();
    }

    private void recordFailedAttempt(String identifier, LocalDateTime now) {
        List<Staff> candidates = staffRepository.findLoginCandidates(identifier);
        if (candidates.size() != 1) {
            return;
        }
        Staff staff = candidates.get(0);
        int attempts = (staff.getFailedAttempts() == null ? 0 : staff.getFailedAttempts()) + 1;
        staff.setFailedAttempts(attempts);
        int maxAttempts = systemConfigService.getIntValue("LOGIN_MAX_FAILED_ATTEMPTS", 5, 1);
        long lockoutMinutes = systemConfigService.getLongValue("LOGIN_LOCKOUT_MINUTES", 10L, 1L);
        if (attempts >= maxAttempts) {
            staff.setLockedUntil(now.plusMinutes(lockoutMinutes));
        }
        staffRepository.save(staff);
    }

    private void safeAudit(Integer staffId, String action, String targetType, String targetId, String detail) {
        try {
            auditLogService.record(staffId, action, targetType, targetId, detail);
        } catch (Exception ex) {
            log.warn("Audit logging failed for action {}: {}", action, ex.getMessage());
        }
    }

    private static String safeAuditValue(String value) {
        if (value == null) {
            return "";
        }
        String clean = value.replace("\r", " ").replace("\n", " ").trim();
        return clean.length() > 100 ? clean.substring(0, 100) : clean;
    }
}
