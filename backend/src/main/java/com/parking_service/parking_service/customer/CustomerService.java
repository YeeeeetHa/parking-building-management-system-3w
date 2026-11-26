package com.parking_service.parking_service.customer;

import com.parking_service.parking_service.blacklist.BlacklistService;
import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.security.LegacyCompatiblePasswordEncoder;
import com.parking_service.parking_service.common.security.RedisOtpService;
import com.parking_service.parking_service.common.security.RedisRateLimiter;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Customer directory administration and customer self-service portal logic.
 */
@Service
@RequiredArgsConstructor
public class CustomerService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final BlacklistService blacklistService;
    private final RedisSessionService sessionService;
    private final RedisOtpService otpService;
    private final RedisRateLimiter rateLimiter;
    private final LegacyCompatiblePasswordEncoder passwordEncoder;
    private final MailService mailService;

    @Transactional(readOnly = true)
    public Map<String, Object> listDirectory(
            String q,
            String statusRaw,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int pageSize) {
        String mappedStatus = mapStatusFilter(statusRaw);
        LocalDateTime start = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime endExclusive = endDate != null ? endDate.plusDays(1).atStartOfDay() : null;
        Specification<Customer> spec = CustomerSpecifications.withFilter(q, mappedStatus, start, endExclusive);
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "customerId"));

        Page<Customer> result = customerRepository.findAll(spec, PageRequest.of(Math.max(0, page - 1), pageSize, sort));
        int total = (int) result.getTotalElements();
        int totalPages = result.getTotalPages();
        int effectivePage = page;
        if (totalPages > 0 && page > totalPages) {
            effectivePage = totalPages;
            result = customerRepository.findAll(spec, PageRequest.of(effectivePage - 1, pageSize, sort));
        } else if (total == 0) {
            effectivePage = 1;
        }

        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> items = result.getContent().stream()
                .map(c -> ApiResponses.obj(
                        "customerId", c.getCustomerId(),
                        "name", ApiResponses.str(c.getName()),
                        "email", ApiResponses.str(c.getEmail()),
                        "status", ApiResponses.str(c.getStatus()),
                        "isLocked", c.getLockedUntil() != null && c.getLockedUntil().isAfter(now),
                        "failedAttempts", c.getFailedAttempts() != null ? c.getFailedAttempts() : 0,
                        "createdAt", ApiResponses.fmtDirDate(c.getCreatedAt())))
                .toList();

        return ApiResponses.ok(
                "customers", items,
                "page", effectivePage,
                "pageSize", pageSize,
                "total", total,
                "totalPages", totalPages);
    }

    @Transactional(readOnly = true)
    public CustomerMapper.CustomerDetailDto getCustomerDetail(Integer customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Target customer account was not found in the repository."));
        return customerMapper.toDetailDto(customer);
    }

    @Transactional
    public String updateStatus(Integer customerId, String newStatus) {
        if (customerId == null || newStatus == null || newStatus.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Both customer ID and target status are mandatory.");
        }
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Specified customer profile could not be retrieved."));

        String cleanStatus = newStatus.trim().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(cleanStatus) && !"LOCKED".equals(cleanStatus) && !"SUSPENDED".equals(cleanStatus)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid account status specified. Accepted values: ACTIVE, LOCKED, SUSPENDED.");
        }
        customer.setStatus(cleanStatus);
        if ("ACTIVE".equals(cleanStatus)) {
            customer.setFailedAttempts(0);
            customer.setLockedUntil(null);
        } else {
            sessionService.revokeAllCustomerSessions(customerId);
        }
        customerRepository.save(customer);
        return cleanStatus;
    }

    @Transactional
    public void blacklistCustomer(Integer customerId, Integer actorStaffId, String reason) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Specified customer record could not be found."));
        String blacklistReason = (reason != null && !reason.trim().isEmpty())
                ? reason.trim()
                : "Administrative enforcement via Customer Management Console.";
        blacklistService.createManual(
                customer.getName(),
                customer.getEmail(),
                null,
                blacklistReason,
                actorStaffId);
        customer.setStatus("SUSPENDED");
        customerRepository.save(customer);
        sessionService.revokeAllCustomerSessions(customerId);
    }

    /* ── Customer Self-Service Portal ────────────────────────────── */

    @Transactional(readOnly = true)
    public CustomerMapper.CustomerProfileDto getActivePortalProfile(Integer customerId) {
        return customerMapper.toProfileDto(requireActiveCustomer(customerId));
    }

    @Transactional
    public CustomerMapper.CustomerProfileDto updatePortalProfile(
            Integer customerId,
            String name,
            String email,
            String identityCard,
            String address,
            String otp) {
        Customer cust = requireActiveCustomer(customerId);
        if (name != null && name.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name cannot be empty.");
        }
        if (email != null && email.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email cannot be empty.");
        }

        if (email != null) {
            String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
            String currentEmail = cust.getEmail() == null ? "" : cust.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!cleanEmail.equals(currentEmail)) {
                if (otp == null || otp.trim().isEmpty()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                            "Verification code (OTP) is required to change your email address.");
                }
                String scope = "change-email:" + currentEmail;
                if (otpService.verifyAndConsumeOtp(scope, cleanEmail, otp.trim())
                        != RedisOtpService.VerifyResult.VALID) {
                    throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired verification code.");
                }
            }
            Customer existing = customerRepository.findFirstByEmailIgnoreCase(cleanEmail).orElse(null);
            if (existing != null && !existing.getCustomerId().equals(cust.getCustomerId())) {
                throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
            }
            cust.setEmail(cleanEmail);
        }

        if (name != null) {
            cust.setName(name.trim());
        }
        if (identityCard != null && !identityCard.trim().isEmpty()) {
            String cleanId = identityCard.trim();
            if (!cleanId.equals(cust.getIdentityCard())) {
                Customer existingId = customerRepository.findFirstByIdentityCard(cleanId).orElse(null);
                if (existingId != null && !existingId.getCustomerId().equals(cust.getCustomerId())) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "An account with this Citizen ID / Passport already exists.");
                }
            }
            cust.setIdentityCard(cleanId);
        } else if (identityCard != null) {
            cust.setIdentityCard(null);
        }
        if (address != null) {
            cust.setAddress(address.trim());
        }

        customerRepository.save(cust);
        return customerMapper.toProfileDto(cust);
    }

    @Transactional(readOnly = true)
    public String sendChangeEmailOtp(Integer customerId, String newEmailRaw, String clientIp) {
        Customer cust = requireActiveCustomer(customerId);
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
        }
        if (newEmailRaw == null || newEmailRaw.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New email address is required.");
        }
        String newEmail = newEmailRaw.trim().toLowerCase(Locale.ROOT);
        String currentEmail = cust.getEmail() == null ? "" : cust.getEmail().trim().toLowerCase(Locale.ROOT);
        if (newEmail.equals(currentEmail)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a different email address.");
        }
        if (customerRepository.findFirstByEmailIgnoreCase(newEmail).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendCustomerEmailChangeOtp(newEmail, cust.getName(), otp)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Verification email could not be sent. Check SMTP settings.");
        }
        otpService.storeOtp("change-email:" + currentEmail, newEmail, otp);
        return newEmail;
    }

    @Transactional
    public void changePortalPassword(
            Integer customerId,
            String oldPassword,
            String newPassword,
            String confirmPassword) {
        Customer cust = requireActiveCustomer(customerId);
        if (isBlank(oldPassword) || isBlank(newPassword) || isBlank(confirmPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "All password fields are required.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password and confirmation do not match.");
        }
        if (newPassword.trim().length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password must be at least 6 characters.");
        }
        String storedHash = cust.getPasswordHash();
        if (storedHash == null || !passwordEncoder.matches(oldPassword.trim(), storedHash.trim())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Current password is incorrect.");
        }
        cust.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        customerRepository.save(cust);
    }

    public Customer requireActiveCustomer(Integer customerId) {
        if (customerId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Unauthenticated session.");
        }
        Customer cust = customerRepository.findById(customerId).orElse(null);
        if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is disabled or no longer exists.");
        }
        return cust;
    }

    private static String mapStatusFilter(String raw) {
        if (raw == null) {
            return null;
        }
        String status = raw.trim().toLowerCase(Locale.ROOT);
        if (status.isEmpty() || "all".equals(status)) {
            return null;
        }
        if ("active".equals(status)) {
            return "ACTIVE";
        }
        if ("suspended".equals(status)) {
            return "SUSPENDED";
        }
        if ("blacklisted".equals(status) || "locked".equals(status)) {
            return "LOCKED";
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
