package com.parking_service.parking_service.account;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.blacklist.BlacklistService;
import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.security.LegacyCompatiblePasswordEncoder;
import com.parking_service.parking_service.common.security.RedisOtpService;
import com.parking_service.parking_service.common.security.RedisRateLimiter;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Unified account management, self-service profile/avatar updates, and customer portal service.
 */
@Service
@RequiredArgsConstructor
public class AccountService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();
    private static final Set<String> ADMIN_MUTABLE_STATUSES = Set.of("ACTIVE", "INACTIVE", "LOCKED", "SUSPENDED", "DELETED");

    private final AccountRepository accountRepository;
    private final AccountMapper accountMapper;
    private final ProfileImageStorageService profileImageStorageService;
    private final AuditLogService auditLogService;
    private final BlacklistService blacklistService;
    private final RedisSessionService sessionService;
    private final RedisOtpService otpService;
    private final RedisRateLimiter rateLimiter;
    private final LegacyCompatiblePasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final AppProperties appProperties;

    /* ── Admin Unified Account Management ────────────────────────── */

    @Transactional(readOnly = true)
    public Map<String, Object> listAccounts(
            String accountTypeRaw,
            String statusRaw,
            String profileCompletedRaw,
            String q,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int pageSize) {
        AccountType accountType = AccountType.fromRaw(accountTypeRaw);
        String status = (statusRaw == null || statusRaw.isBlank() || "ALL".equalsIgnoreCase(statusRaw.trim()))
                ? null
                : statusRaw.trim().toUpperCase(Locale.ROOT);
        Boolean profileCompleted = parseNullableBoolean(profileCompletedRaw);
        LocalDateTime start = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime endExclusive = endDate != null ? endDate.plusDays(1).atStartOfDay() : null;

        Specification<Account> spec = AccountSpecifications.withFilter(
                accountType, status, profileCompleted, q, start, endExclusive);
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "accountId"));
        Page<Account> result = accountRepository.findAll(spec, PageRequest.of(Math.max(0, page - 1), pageSize, sort));

        int total = (int) result.getTotalElements();
        int totalPages = result.getTotalPages();
        int effectivePage = page;
        if (totalPages > 0 && page > totalPages) {
            effectivePage = totalPages;
            result = accountRepository.findAll(spec, PageRequest.of(effectivePage - 1, pageSize, sort));
        } else if (total == 0) {
            effectivePage = 1;
        }

        Set<Integer> onlineIds = sessionService.getOnlineAccountIds();
        List<AccountMapper.AccountDirectoryItemDto> items = result.getContent().stream()
                .map(acc -> accountMapper.toDirectoryItem(acc, onlineIds.contains(acc.getAccountId())))
                .toList();

        return ApiResponses.ok(
                "accounts", items,
                "page", effectivePage,
                "pageSize", pageSize,
                "total", total,
                "totalPages", totalPages);
    }

    @Transactional(readOnly = true)
    public AccountMapper.AccountDirectoryItemDto getAccountDetail(Integer accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> ApiException.withErrorKey(
                        HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found."));
        return accountMapper.toDirectoryItem(account, sessionService.isOnline(accountId));
    }

    @Transactional
    public AccountMapper.AccountSummaryDto createAccountByAdmin(
            Integer actorAccountId,
            String accountTypeRaw,
            String nameRaw,
            String emailRaw,
            String phoneRaw,
            String passwordRaw,
            String businessNameRaw,
            String identityCardRaw,
            String addressRaw) {
        AccountType type = AccountType.fromRaw(accountTypeRaw);
        if (type == null) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "accountType must be CUSTOMER, PARKING_OWNER, or ADMIN.");
        }
        String name = InputPatterns.normalizeSpaces(nameRaw);
        if (!InputPatterns.isValidEnglishVietnameseName(name)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Name must be 2-100 English or Vietnamese letters.");
        }
        String email = normalizeEmail(emailRaw);
        if (!InputPatterns.isValidEmail(email)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Must be a valid email address.");
        }
        if (passwordRaw == null || passwordRaw.trim().length() < 6 || passwordRaw.length() > 64) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Password must be between 6 and 64 characters.");
        }
        if (accountRepository.findFirstByEmailIgnoreCase(email).isPresent()) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                    "An account with this email already exists.");
        }

        String phone = normalizeOptionalPhone(phoneRaw);
        String identityCard = normalizeOptionalIdentityCard(identityCardRaw);
        if (identityCard != null && accountRepository.findFirstByIdentityCard(identityCard).isPresent()) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "IDENTITY_CARD_ALREADY_EXISTS",
                    "An account with this Citizen ID / Passport already exists.");
        }

        String businessName = trimToNull(businessNameRaw);
        String address = trimToNull(addressRaw);
        boolean completed = type != AccountType.PARKING_OWNER
                || (phone != null && businessName != null && identityCard != null && address != null);

        LocalDateTime now = LocalDateTime.now();
        Account created = Account.builder()
                .accountType(type)
                .name(name)
                .email(email)
                .phone(phone)
                .passwordHash(passwordEncoder.encode(passwordRaw))
                .identityCard(identityCard)
                .address(address)
                .businessName(businessName)
                .profileCompleted(completed)
                .profileCompletedAt(completed ? now : null)
                .status("ACTIVE")
                .failedAttempts(0)
                .createdAt(now)
                .updatedAt(now)
                .build();
        created = accountRepository.save(created);
        auditLogService.record(actorAccountId, "ACCOUNT_CREATE", "Account",
                String.valueOf(created.getAccountId()), "accountType=" + type.name());
        return accountMapper.toSummaryDto(created);
    }

    @Transactional
    public AccountMapper.AccountSummaryDto updateAccountByAdmin(
            Integer actorAccountId,
            Integer targetAccountId,
            String nameRaw,
            String emailRaw,
            String phoneRaw,
            String businessNameRaw,
            String addressRaw) {
        Account target = accountRepository.findById(targetAccountId)
                .orElseThrow(() -> ApiException.withErrorKey(
                        HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found."));
        if (target.getAccountType() == AccountType.ADMIN
                && (actorAccountId == null || !actorAccountId.equals(targetAccountId))) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Administrators cannot modify peer admin accounts.");
        }
        if (isProtectedSuperAdmin(target.getEmail()) && !actorAccountId.equals(targetAccountId)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Protected super-admin accounts cannot be modified.");
        }

        String name = InputPatterns.normalizeSpaces(nameRaw);
        if (!InputPatterns.isValidEnglishVietnameseName(name)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Name must be 2-100 English or Vietnamese letters.");
        }
        String email = normalizeEmail(emailRaw);
        if (!InputPatterns.isValidEmail(email)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Must be a valid email address.");
        }
        if (accountRepository.existsByEmailIgnoreCaseAndAccountIdNot(email, targetAccountId)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                    "An account with this email already exists.");
        }

        target.setName(name);
        target.setEmail(email);
        if (phoneRaw != null) {
            target.setPhone(normalizeOptionalPhone(phoneRaw));
        }
        if (businessNameRaw != null) {
            target.setBusinessName(trimToNull(businessNameRaw));
        }
        if (addressRaw != null) {
            target.setAddress(trimToNull(addressRaw));
        }
        accountRepository.save(target);
        auditLogService.record(actorAccountId, "ACCOUNT_UPDATE", "Account",
                String.valueOf(targetAccountId), "email=" + email);
        return accountMapper.toSummaryDto(target);
    }

    @Transactional
    public AccountMapper.AccountSummaryDto updateAccountStatusByAdmin(
            Integer actorAccountId,
            Integer targetAccountId,
            String statusRaw,
            String reasonRaw) {
        if (actorAccountId != null && actorAccountId.equals(targetAccountId)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "You cannot lock or deactivate your own account.");
        }
        Account target = accountRepository.findById(targetAccountId)
                .orElseThrow(() -> ApiException.withErrorKey(
                        HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found."));
        if (target.getAccountType() == AccountType.ADMIN || isProtectedSuperAdmin(target.getEmail())) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Administrators cannot lock or deactivate peer admin accounts.");
        }
        String cleanStatus = statusRaw == null ? "" : statusRaw.trim().toUpperCase(Locale.ROOT);
        if (!ADMIN_MUTABLE_STATUSES.contains(cleanStatus)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Invalid status. Allowed: ACTIVE, INACTIVE, LOCKED, SUSPENDED, DELETED.");
        }

        target.setStatus(cleanStatus);
        if ("ACTIVE".equals(cleanStatus)) {
            target.setFailedAttempts(0);
            target.setLockedUntil(null);
        } else {
            sessionService.revokeAllSessions(targetAccountId);
        }
        accountRepository.save(target);

        String reason = trimToNull(reasonRaw);
        if ("INACTIVE".equals(cleanStatus) || "SUSPENDED".equals(cleanStatus) || "LOCKED".equals(cleanStatus)) {
            if (reason != null) {
                mailService.sendStaffLockNoticeAsync(target.getEmail(), target.getName(), reason);
            }
        } else if ("DELETED".equals(cleanStatus) && reason != null) {
            mailService.sendStaffRemovalNoticeAsync(target.getEmail(), target.getName(), reason);
        }
        auditLogService.record(actorAccountId, "ACCOUNT_STATUS_" + cleanStatus, "Account",
                String.valueOf(targetAccountId), reason != null ? "reason=" + reason : "status=" + cleanStatus);
        return accountMapper.toSummaryDto(target);
    }

    @Transactional
    public void blacklistAccountByAdmin(Integer actorAccountId, Integer targetAccountId, String reasonRaw) {
        Account target = accountRepository.findById(targetAccountId)
                .orElseThrow(() -> ApiException.withErrorKey(
                        HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found."));
        if (target.getAccountType() == AccountType.ADMIN || isProtectedSuperAdmin(target.getEmail())) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Cannot blacklist an administrator account.");
        }
        String reason = trimToNull(reasonRaw);
        if (reason == null) {
            reason = "Administrative enforcement via Account Management Console.";
        }
        blacklistService.createManual(target.getName(), target.getEmail(), null, reason, actorAccountId);
        target.setStatus("SUSPENDED");
        accountRepository.save(target);
        sessionService.revokeAllSessions(targetAccountId);
    }

    /* ── Self-Service Profile, Avatar & Password (/api/v1/me/**) ─── */

    @Transactional(readOnly = true)
    public Map<String, Object> getOwnProfile(Integer accountId) {
        Account acc = requireActiveAccount(accountId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", Boolean.TRUE);
        res.put("account", accountMapper.toSummaryDto(acc));
        res.put("accountId", acc.getAccountId());
        res.put("accountType", acc.getAccountType().name());
        res.put("profileCompleted", acc.isProfileCompleted());
        res.put("name", ApiResponses.str(acc.getName()));
        res.put("email", ApiResponses.str(acc.getEmail()));
        res.put("phone", ApiResponses.str(acc.getPhone()));
        res.put("profilePicture", ApiResponses.str(acc.getProfilePicture()));
        return res;
    }

    @Transactional
    public AccountMapper.AccountSummaryDto updateOwnProfile(Integer accountId, String emailRaw, String phoneRaw) {
        Account acc = requireActiveAccount(accountId);
        if (emailRaw != null && !emailRaw.trim().isEmpty()) {
            String cleanEmail = normalizeEmail(emailRaw);
            if (!InputPatterns.isValidEmail(cleanEmail)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Invalid email format.");
            }
            if (accountRepository.existsByEmailIgnoreCaseAndAccountIdNot(cleanEmail, accountId)) {
                throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                        "This email is already used by another account.");
            }
            acc.setEmail(cleanEmail);
        }
        if (phoneRaw != null) {
            acc.setPhone(normalizeOptionalPhone(phoneRaw));
        }
        acc = accountRepository.save(acc);
        return accountMapper.toSummaryDto(acc);
    }

    @Transactional
    public String uploadProfilePicture(Integer accountId, MultipartFile file) {
        Account acc = requireActiveAccount(accountId);
        String newPath = profileImageStorageService.storeProfilePicture(accountId, acc.getProfilePicture(), file);
        acc.setProfilePicture(newPath);
        accountRepository.save(acc);
        return newPath;
    }

    @Transactional
    public void changeOwnPassword(
            Integer accountId,
            String oldPassword,
            String newPassword,
            String confirmPassword) {
        if (isBlank(oldPassword) || isBlank(newPassword) || isBlank(confirmPassword)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "All password fields are required.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH",
                    "New password and confirmation do not match.");
        }
        if (newPassword.trim().length() < 6 || newPassword.length() > 64) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "New password must be between 6 and 64 characters.");
        }
        Account acc = requireActiveAccount(accountId);
        if (acc.getPasswordHash() == null
                || !passwordEncoder.matches(oldPassword, acc.getPasswordHash().trim())) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "Current password is incorrect.");
        }
        if (isProtectedSuperAdmin(acc.getEmail())) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Protected super-admin password cannot be modified.");
        }
        acc.setPasswordHash(passwordEncoder.encode(newPassword));
        accountRepository.save(acc);
    }

    /* ── Customer Portal (/api/v1/customer/**) ───────────────────── */

    @Transactional(readOnly = true)
    public AccountMapper.AccountSummaryDto getCustomerProfile(Integer accountId) {
        Account acc = requireActiveAccount(accountId);
        if (acc.getAccountType() != AccountType.CUSTOMER) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN", "Customer account required.");
        }
        return accountMapper.toSummaryDto(acc);
    }

    @Transactional
    public AccountMapper.AccountSummaryDto updateCustomerProfile(
            Integer accountId,
            String nameRaw,
            String emailRaw,
            String phoneRaw,
            String identityCardRaw,
            String addressRaw,
            String otp) {
        Account acc = requireActiveAccount(accountId);
        if (acc.getAccountType() != AccountType.CUSTOMER) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN", "Customer account required.");
        }

        if (nameRaw != null) {
            String cleanName = InputPatterns.normalizeSpaces(nameRaw);
            if (!InputPatterns.isValidEnglishVietnameseName(cleanName)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Name must be 2-100 English or Vietnamese letters.");
            }
            acc.setName(cleanName);
        }

        if (emailRaw != null) {
            String cleanEmail = normalizeEmail(emailRaw);
            if (!InputPatterns.isValidEmail(cleanEmail)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Must be a valid email address.");
            }
            String currentEmail = acc.getEmail() == null ? "" : acc.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!cleanEmail.equals(currentEmail)) {
                if (isBlank(otp)) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "Verification code (OTP) is required to change your email address.");
                }
                if (otpService.verifyAndConsumeOtp("change-email:" + currentEmail, cleanEmail, otp.trim())
                        != RedisOtpService.VerifyResult.VALID) {
                    throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "INVALID_OR_EXPIRED_OTP",
                            "Invalid or expired verification code.");
                }
            }
            if (accountRepository.existsByEmailIgnoreCaseAndAccountIdNot(cleanEmail, accountId)) {
                throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                        "An account with this email already exists.");
            }
            acc.setEmail(cleanEmail);
        }

        if (phoneRaw != null) {
            acc.setPhone(normalizeOptionalPhone(phoneRaw));
        }

        if (identityCardRaw != null) {
            String cleanId = normalizeOptionalIdentityCard(identityCardRaw);
            if (cleanId != null && !cleanId.equals(acc.getIdentityCard())) {
                Account existing = accountRepository.findFirstByIdentityCard(cleanId).orElse(null);
                if (existing != null && !existing.getAccountId().equals(accountId)) {
                    throw ApiException.withErrorKey(HttpStatus.CONFLICT, "IDENTITY_CARD_ALREADY_EXISTS",
                            "An account with this Citizen ID / Passport already exists.");
                }
            }
            acc.setIdentityCard(cleanId);
        }

        if (addressRaw != null) {
            String trimmed = addressRaw.trim();
            if (!trimmed.isEmpty() && (trimmed.length() < 5 || trimmed.length() > 255)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Address must be between 5 and 255 characters.");
            }
            acc.setAddress(trimmed.isEmpty() ? null : trimmed);
        }

        acc = accountRepository.save(acc);
        return accountMapper.toSummaryDto(acc);
    }

    @Transactional(readOnly = true)
    public String sendChangeEmailOtp(Integer accountId, String newEmailRaw, String clientIp) {
        Account acc = requireActiveAccount(accountId);
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
        }
        String newEmail = normalizeEmail(newEmailRaw);
        if (!InputPatterns.isValidEmail(newEmail)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Valid new email address is required.");
        }
        String currentEmail = acc.getEmail() == null ? "" : acc.getEmail().trim().toLowerCase(Locale.ROOT);
        if (newEmail.equals(currentEmail)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Please enter a different email address.");
        }
        if (accountRepository.findFirstByEmailIgnoreCase(newEmail).isPresent()) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS",
                    "An account with this email already exists.");
        }
        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendCustomerEmailChangeOtp(newEmail, acc.getName(), otp)) {
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_DELIVERY_FAILED",
                    "Verification email could not be sent. Check SMTP settings.");
        }
        otpService.storeOtp("change-email:" + currentEmail, newEmail, otp);
        return newEmail;
    }

    public boolean isProtectedSuperAdmin(String email) {
        if (email == null) {
            return false;
        }
        String norm = email.trim().toLowerCase(Locale.ROOT);
        return appProperties.getSecurity().getProtectedSuperAdmins().stream()
                .filter(e -> e != null && !e.isBlank())
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .anyMatch(norm::equals);
    }

    public Account requireActiveAccount(Integer accountId) {
        if (accountId == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required.");
        }
        Account acc = accountRepository.findById(accountId).orElse(null);
        if (acc == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Account not found.");
        }
        if (!"ACTIVE".equalsIgnoreCase(acc.getStatus())) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_" + acc.getStatus().toUpperCase(Locale.ROOT),
                    "Account is not active.");
        }
        return acc;
    }

    private String normalizeOptionalPhone(String phoneRaw) {
        if (phoneRaw == null || phoneRaw.trim().isEmpty()) {
            return null;
        }
        String norm = InputPatterns.normalizePhone(phoneRaw);
        if (!InputPatterns.isValidPhone(norm)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Invalid phone number format.");
        }
        return norm;
    }

    private String normalizeOptionalIdentityCard(String idRaw) {
        if (idRaw == null || idRaw.trim().isEmpty()) {
            return null;
        }
        String trimmed = idRaw.trim().toUpperCase(Locale.ROOT);
        if (!InputPatterns.isValidIdentityCard(trimmed)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Identity card must be 9-30 alphanumeric characters.");
        }
        return trimmed;
    }

    private static Boolean parseNullableBoolean(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        if ("true".equalsIgnoreCase(raw.trim())) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(raw.trim())) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : raw.trim();
    }

    private static boolean isBlank(String raw) {
        return raw == null || raw.trim().isEmpty();
    }
}
