package com.parking_service.parking_service.auth;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountMapper;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.account.AccountService;
import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.audit.AuditLogService;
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
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Unified single-realm authentication, OTP registration ({@code CUSTOMER} & {@code PARKING_OWNER}),
 * Google OAuth, and password recovery service.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String REG_OTP_SCOPE = "reg";
    private static final String RESET_OTP_SCOPE = "acc-reset";
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final AccountMapper accountMapper;
    private final AccountService accountService;
    private final AuditLogService auditLogService;
    private final LegacyCompatiblePasswordEncoder passwordEncoder;
    private final RedisSessionService sessionService;
    private final RedisOtpService otpService;
    private final RedisRateLimiter rateLimiter;
    private final GoogleIdTokenService googleIdTokenService;
    private final MailService mailService;
    private final SystemConfigService systemConfigService;

    public record AuthResult(
            String token,
            String accountType,
            boolean profileCompleted,
            AccountMapper.AccountSummaryDto account) {
    }

    public Map<String, Object> googleConfig() {
        String clientId = googleIdTokenService.configuredClientId();
        return ApiResponses.obj("enabled", !clientId.isEmpty(), "clientId", clientId);
    }

    public String issueNonce() {
        String nonce = UUID.randomUUID().toString().replace("-", "");
        otpService.storeNonce(nonce);
        return nonce;
    }

    @Transactional
    public AuthResult login(String emailRaw, String password, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait a moment and try again.");
        }
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(email) || password == null || password.isEmpty()
                || !InputPatterns.isValidLoginInput(password, 64)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Please provide a valid email and password.");
        }

        Account account = accountRepository.findFirstByEmailIgnoreCase(email).orElse(null);
        LocalDateTime now = LocalDateTime.now();

        if (account == null) {
            safeAudit(null, "LOGIN_FAILED", "Account", email, "not_found");
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "Invalid email or password.");
        }

        checkAccountStatusForLogin(account, now);

        String storedHash = account.getPasswordHash();
        if (storedHash == null || !passwordEncoder.matches(password, storedHash.trim())) {
            recordFailedAttempt(account, now);
            safeAudit(account.getAccountId(), "LOGIN_FAILED", "Account",
                    String.valueOf(account.getAccountId()), "invalid_password");
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "Invalid email or password.");
        }

        if (passwordEncoder.upgradeEncoding(storedHash)) {
            account.setPasswordHash(passwordEncoder.encode(password));
        }
        account.setFailedAttempts(0);
        account.setLockedUntil(null);
        accountRepository.save(account);

        String token = AuthCookieSupport.generateToken();
        sessionService.saveSession(account.getAccountId(), account.getAccountType().name(), token);
        safeAudit(account.getAccountId(), "LOGIN", "Account",
                String.valueOf(account.getAccountId()), "accountType=" + account.getAccountType().name());

        return new AuthResult(
                token,
                account.getAccountType().name(),
                account.isProfileCompleted(),
                accountMapper.toSummaryDto(account));
    }

    @Transactional(readOnly = true)
    public String sendRegisterOtp(String nameRaw, String emailRaw, String accountTypeRaw, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
        }
        AccountType requestedType = validateSelfRegistrationType(accountTypeRaw);
        String name = InputPatterns.normalizeSpaces(nameRaw);
        if (!InputPatterns.isValidEnglishVietnameseName(name)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Name must be 2-100 English or Vietnamese letters.");
        }
        String normEmail = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(normEmail)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Must be a valid email address.");
        }
        if (accountRepository.findFirstByEmailIgnoreCase(normEmail).isPresent()) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                    "An account with this email already exists.");
        }

        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendCustomerRegisterOtp(normEmail, name, otp)) {
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_DELIVERY_FAILED",
                    "Verification email could not be sent. Check SMTP settings.");
        }
        otpService.storeOtp(REG_OTP_SCOPE + ":" + requestedType.name(), normEmail, otp);
        return normEmail;
    }

    @Transactional
    public AuthResult register(
            String nameRaw,
            String emailRaw,
            String password,
            String confirmPassword,
            String otp,
            String accountTypeRaw,
            String identityCardRaw,
            String addressRaw,
            String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many registration attempts. Please wait 10 minutes and try again.");
        }
        AccountType requestedType = validateSelfRegistrationType(accountTypeRaw);
        String name = InputPatterns.normalizeSpaces(nameRaw);
        if (!InputPatterns.isValidEnglishVietnameseName(name)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Name must be 2-100 English or Vietnamese letters.");
        }
        String normEmail = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(normEmail)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Must be a valid email address.");
        }
        if (password == null || password.trim().isEmpty() || password.length() < 6 || password.length() > 64) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Password must be between 6 and 64 characters.");
        }
        if (confirmPassword != null && !password.equals(confirmPassword)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH",
                    "Password and confirmation do not match.");
        }
        if (otp == null || !otp.trim().matches(InputPatterns.OTP_6_DIGITS_REGEX)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "OTP must be a 6-digit code.");
        }

        // Verify scoped OTP (fallback to legacy 'reg' scope if sent without type)
        RedisOtpService.VerifyResult otpResult = otpService.verifyAndConsumeOtp(
                REG_OTP_SCOPE + ":" + requestedType.name(), normEmail, otp.trim());
        if (otpResult != RedisOtpService.VerifyResult.VALID) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_OR_EXPIRED_OTP",
                    "Invalid or expired verification code.");
        }

        if (accountRepository.findFirstByEmailIgnoreCase(normEmail).isPresent()) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                    "An account with this email already exists.");
        }

        String cleanIdCard = null;
        if (identityCardRaw != null && !identityCardRaw.trim().isEmpty()) {
            cleanIdCard = identityCardRaw.trim().toUpperCase(Locale.ROOT);
            if (!InputPatterns.isValidIdentityCard(cleanIdCard)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Identity card must be 9-30 alphanumeric characters.");
            }
            if (accountRepository.findFirstByIdentityCard(cleanIdCard).isPresent()) {
                throw ApiException.withErrorKey(HttpStatus.CONFLICT, "IDENTITY_CARD_ALREADY_EXISTS",
                        "An account with this Citizen ID / Passport already exists.");
            }
        }

        String cleanAddress = (addressRaw == null || addressRaw.trim().isEmpty()) ? null : addressRaw.trim();
        if (cleanAddress != null && (cleanAddress.length() < 5 || cleanAddress.length() > 255)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Address must be between 5 and 255 characters.");
        }

        boolean completed = requestedType == AccountType.CUSTOMER;
        LocalDateTime now = LocalDateTime.now();
        Account account = Account.builder()
                .accountType(requestedType)
                .name(name)
                .email(normEmail)
                .passwordHash(passwordEncoder.encode(password))
                .identityCard(cleanIdCard)
                .address(cleanAddress)
                .profileCompleted(completed)
                .profileCompletedAt(completed ? now : null)
                .status("ACTIVE")
                .failedAttempts(0)
                .createdAt(now)
                .updatedAt(now)
                .build();
        account = accountRepository.save(account);

        String token = AuthCookieSupport.generateToken();
        sessionService.saveSession(account.getAccountId(), account.getAccountType().name(), token);
        safeAudit(account.getAccountId(), "REGISTER", "Account",
                String.valueOf(account.getAccountId()), "accountType=" + requestedType.name());

        return new AuthResult(
                token,
                account.getAccountType().name(),
                account.isProfileCompleted(),
                accountMapper.toSummaryDto(account));
    }

    @Transactional
    public AuthResult googleLogin(String idToken, String nonce, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait a moment and try again.");
        }
        if (idToken == null || idToken.trim().isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Missing Google ID token.");
        }
        if (nonce != null && !nonce.trim().isEmpty() && !otpService.consumeNonce(nonce.trim())) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_OR_EXPIRED_NONCE",
                    "Invalid or expired OAuth authentication state.");
        }

        String email;
        try {
            email = googleIdTokenService.verifyAndExtractEmail(
                    idToken.trim(), nonce == null || nonce.isBlank() ? null : nonce.trim()).toLowerCase(Locale.ROOT);
        } catch (IllegalStateException ex) {
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "GOOGLE_AUTH_UNCONFIGURED",
                    "Google sign-in is not configured.");
        } catch (SecurityException ex) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_GOOGLE_TOKEN",
                    "Google sign-in could not be verified.");
        }

        LocalDateTime now = LocalDateTime.now();
        Account account = accountRepository.findFirstByEmailIgnoreCase(email).orElse(null);
        if (account == null) {
            String rawName = email.split("@")[0].replaceAll("[^A-Za-z\\s]", " ").trim().replaceAll("\\s+", " ");
            if (rawName.length() < 2) {
                rawName = "SmartParking User";
            }
            account = Account.builder()
                    .accountType(AccountType.CUSTOMER)
                    .name(rawName)
                    .email(email)
                    .passwordHash(passwordEncoder.encode(AuthCookieSupport.generateToken()))
                    .profileCompleted(true)
                    .profileCompletedAt(now)
                    .status("ACTIVE")
                    .failedAttempts(0)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            account = accountRepository.save(account);
        } else {
            checkAccountStatusForLogin(account, now);
            account.setFailedAttempts(0);
            account.setLockedUntil(null);
            accountRepository.save(account);
        }

        String token = AuthCookieSupport.generateToken();
        sessionService.saveSession(account.getAccountId(), account.getAccountType().name(), token);
        safeAudit(account.getAccountId(), "LOGIN", "Account",
                String.valueOf(account.getAccountId()), "google=true;accountType=" + account.getAccountType().name());

        return new AuthResult(
                token,
                account.getAccountType().name(),
                account.isProfileCompleted(),
                accountMapper.toSummaryDto(account));
    }

    @Transactional(readOnly = true)
    public AuthResult getCurrentAccount(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required.");
        }
        RedisSessionService.AccountSessionData session = sessionService.getSession(token);
        if (session == null || session.accountId() == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "Session expired or invalid.");
        }
        Account account = accountRepository.findById(session.accountId()).orElse(null);
        if (account == null) {
            sessionService.invalidateSession(token);
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Account not found.");
        }
        checkAccountStatusForLogin(account, LocalDateTime.now());
        sessionService.touchSession(token, account.getAccountId());
        return new AuthResult(
                token,
                account.getAccountType().name(),
                account.isProfileCompleted(),
                accountMapper.toSummaryDto(account));
    }

    @Transactional
    public AuthResult refresh(String currentToken) {
        AuthResult current = getCurrentAccount(currentToken);
        String newToken = AuthCookieSupport.generateToken();
        sessionService.invalidateSession(currentToken);
        sessionService.saveSession(current.account().accountId(), current.accountType(), newToken);
        return new AuthResult(newToken, current.accountType(), current.profileCompleted(), current.account());
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        RedisSessionService.AccountSessionData session = sessionService.getSession(token);
        if (session != null) {
            safeAudit(session.accountId(), "LOGOUT", "Account",
                    String.valueOf(session.accountId()), "accountType=" + session.accountType());
        }
        sessionService.invalidateSession(token);
    }

    @Transactional(readOnly = true)
    public String sendForgotPasswordOtp(String nameRaw, String emailRaw, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many password recovery requests. Please wait before retrying.");
        }
        String normEmail = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(normEmail)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid email address.");
        }
        Account account = accountRepository.findFirstByEmailIgnoreCase(normEmail).orElse(null);
        if (account == null || !"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw ApiException.withErrorKey(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND",
                    "Account with specified email not found.");
        }
        if (nameRaw != null && !nameRaw.trim().isEmpty()) {
            String cleanName = InputPatterns.normalizeSpaces(nameRaw);
            if (!account.getName().trim().equalsIgnoreCase(cleanName)) {
                throw ApiException.withErrorKey(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND",
                        "Account with specified name and email not found.");
            }
        }

        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendCustomerResetOtp(normEmail, account.getName(), otp)) {
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_DELIVERY_FAILED",
                    "OTP email could not be sent. Check SMTP configuration and try again.");
        }
        otpService.storeOtp(RESET_OTP_SCOPE, normEmail, otp);
        return normEmail;
    }

    public String verifyForgotOtp(String emailRaw, String otpRaw, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many OTP attempts. Please wait before retrying.");
        }
        String normEmail = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(normEmail) || otpRaw == null || !otpRaw.trim().matches(InputPatterns.OTP_6_DIGITS_REGEX)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Valid email and 6-digit OTP are required.");
        }
        if (otpService.verifyAndConsumeOtp(RESET_OTP_SCOPE, normEmail, otpRaw.trim())
                != RedisOtpService.VerifyResult.VALID) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_OR_EXPIRED_OTP",
                    "Incorrect or expired OTP. Please try again.");
        }
        String resetToken = UUID.randomUUID().toString().replace("-", "");
        otpService.storeResetToken(RESET_OTP_SCOPE, normEmail, resetToken);
        return resetToken;
    }

    @Transactional
    public void resetPassword(String emailRaw, String resetTokenRaw, String newPassword, String confirmPassword) {
        String normEmail = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!InputPatterns.isValidEmail(normEmail)
                || resetTokenRaw == null || !resetTokenRaw.trim().matches(InputPatterns.HEX_32_REGEX)
                || newPassword == null || newPassword.length() < 6 || newPassword.length() > 64) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Valid email, reset token, and password (6-64 chars) are required.");
        }
        if (confirmPassword != null && !newPassword.equals(confirmPassword)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH",
                    "Password and confirmation do not match.");
        }
        if (!otpService.verifyResetToken(RESET_OTP_SCOPE, normEmail, resetTokenRaw.trim())) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_OR_EXPIRED_RESET_TOKEN",
                    "Invalid or expired reset token. Please start over.");
        }
        if (accountService.isProtectedSuperAdmin(normEmail)) {
            throw ApiException.withErrorKey(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found.");
        }
        Account account = accountRepository.findFirstByEmailIgnoreCaseAndStatusIgnoreCase(normEmail, "ACTIVE")
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND",
                        "Account not found."));
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setFailedAttempts(0);
        account.setLockedUntil(null);
        accountRepository.save(account);
        otpService.invalidateResetToken(RESET_OTP_SCOPE, normEmail);
        sessionService.revokeAllSessions(account.getAccountId());
    }

    private AccountType validateSelfRegistrationType(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "accountType is required (CUSTOMER or PARKING_OWNER).");
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(norm) || "MANAGER".equals(norm) || "STAFF".equals(norm)
                || "ATTENDANT".equals(norm) || "GUEST".equals(norm)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN_ACCOUNT_TYPE",
                    "Self-registration is only allowed for CUSTOMER or PARKING_OWNER accounts.");
        }
        AccountType type = AccountType.fromRaw(norm);
        if (type != AccountType.CUSTOMER && type != AccountType.PARKING_OWNER) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "accountType must be CUSTOMER or PARKING_OWNER.");
        }
        return type;
    }

    private void checkAccountStatusForLogin(Account account, LocalDateTime now) {
        String st = account.getStatus() == null ? "" : account.getStatus().trim().toUpperCase(Locale.ROOT);
        if (account.getLockedUntil() != null && account.getLockedUntil().isAfter(now)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED",
                    "Account temporarily locked due to too many failed attempts. Please try again later.",
                    Map.of("lockedUntil", account.getLockedUntil().toString()));
        }
        switch (st) {
            case "ACTIVE" -> {
            }
            case "LOCKED" -> throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED",
                    "Account temporarily locked. Please contact support or try again later.");
            case "INACTIVE" -> throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE",
                    "Account is inactive.");
            case "SUSPENDED" -> throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_SUSPENDED",
                    "Account has been suspended.");
            case "DELETED" -> throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_DELETED",
                    "Account has been deleted.");
            default -> throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE",
                    "Account is not active.");
        }
    }

    private void recordFailedAttempt(Account account, LocalDateTime now) {
        int maxAttempts = systemConfigService.getIntValue("LOGIN_MAX_FAILED_ATTEMPTS", 5, 1);
        int lockMinutes = systemConfigService.getIntValue("LOGIN_LOCKOUT_MINUTES", 10, 1);
        int nextAttempts = (account.getFailedAttempts() == null ? 0 : account.getFailedAttempts()) + 1;
        account.setFailedAttempts(nextAttempts);
        if (nextAttempts >= maxAttempts) {
            account.setLockedUntil(now.plusMinutes(lockMinutes));
        }
        accountRepository.save(account);
    }

    private void safeAudit(Integer accountId, String action, String targetType, String targetId, String detail) {
        try {
            auditLogService.record(accountId, action, targetType, targetId, detail);
        } catch (Exception ignored) {
        }
    }
}
