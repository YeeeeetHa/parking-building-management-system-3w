package com.parking_service.parking_service.auth;

import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.security.GoogleIdTokenService;
import com.parking_service.parking_service.common.security.LegacyCompatiblePasswordEncoder;
import com.parking_service.parking_service.common.security.RedisOtpService;
import com.parking_service.parking_service.common.security.RedisRateLimiter;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.customer.Customer;
import com.parking_service.parking_service.customer.CustomerMapper;
import com.parking_service.parking_service.customer.CustomerRepository;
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
 * Customer authentication, registration OTP, Google JIT sign-in, and password recovery service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerAuthService {

    private static final String REG_OTP_SCOPE = "reg";
    private static final String RESET_OTP_SCOPE = "cust";
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final LegacyCompatiblePasswordEncoder passwordEncoder;
    private final RedisSessionService sessionService;
    private final RedisOtpService otpService;
    private final RedisRateLimiter rateLimiter;
    private final GoogleIdTokenService googleIdTokenService;
    private final MailService mailService;
    private final SystemConfigService systemConfigService;

    public record CustomerLoginResult(String token, CustomerMapper.CustomerProfileDto customer) {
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

    @Transactional(readOnly = true)
    public CustomerMapper.CustomerProfileDto getCurrentCustomer(String token) {
        Integer customerId = token == null ? null : sessionService.getCustomerIdByToken(token);
        if (customerId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Unauthenticated session.");
        }
        sessionService.touchCustomerSession(token, customerId);
        Customer customer = customerRepository.findById(customerId).orElse(null);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is disabled or no longer exists.");
        }
        return customerMapper.toProfileDto(customer);
    }

    @Transactional
    public CustomerLoginResult login(String identifier, String password, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait 10 minutes and try again.");
        }
        if (identifier == null || password == null || identifier.trim().isEmpty() || password.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter your email and password.");
        }

        String cleanId = identifier.trim();
        List<Customer> candidates = customerRepository.findAllByEmailIgnoreCase(cleanId);
        Customer matched = null;
        for (Customer candidate : candidates) {
            String stored = candidate.getPasswordHash();
            if (stored != null && passwordEncoder.matches(password, stored.trim())) {
                matched = candidate;
                break;
            }
        }

        LocalDateTime now = LocalDateTime.now();
        if (matched != null) {
            if (matched.getLockedUntil() != null && matched.getLockedUntil().isAfter(now)) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Account is temporarily locked due to failed attempts. Try again in 10 minutes.");
            }
            if ("LOCKED".equalsIgnoreCase(matched.getStatus())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Account is temporarily locked due to failed attempts. Try again in 10 minutes.");
            }
            if (!"ACTIVE".equalsIgnoreCase(matched.getStatus())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Your customer account has been suspended or deactivated.");
            }

            if (passwordEncoder.upgradeEncoding(matched.getPasswordHash())) {
                matched.setPasswordHash(passwordEncoder.encode(password));
            }
            matched.setFailedAttempts(0);
            matched.setLockedUntil(null);
            customerRepository.save(matched);

            String token = AuthCookieSupport.generateToken();
            sessionService.saveCustomerSession(matched.getCustomerId(), token);
            return new CustomerLoginResult(token, customerMapper.toProfileDto(matched));
        }

        recordFailedAttempt(cleanId, now);
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
    }

    @Transactional(readOnly = true)
    public String sendRegisterOtp(String name, String email, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
        }
        if (email == null || email.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email is required.");
        }
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (customerRepository.findFirstByEmailIgnoreCase(normEmail).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        String displayName = (name == null || name.trim().isEmpty()) ? "there" : name.trim();
        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendCustomerRegisterOtp(normEmail, displayName, otp)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Verification email could not be sent. Check SMTP settings.");
        }
        otpService.storeOtp(REG_OTP_SCOPE, normEmail, otp);
        return normEmail;
    }

    @Transactional
    public CustomerLoginResult register(
            String name,
            String email,
            String password,
            String identityCard,
            String address,
            String otp,
            String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many registration attempts. Please wait 10 minutes and try again.");
        }
        if (name == null || name.trim().isEmpty()
                || email == null || email.trim().isEmpty()
                || password == null || password.trim().length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Please provide a valid name, email, and password (at least 6 characters).");
        }
        if (otp == null || otp.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Verification code (OTP) is required.");
        }

        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (otpService.verifyAndConsumeOtp(REG_OTP_SCOPE, normEmail, otp.trim())
                != RedisOtpService.VerifyResult.VALID) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired verification code.");
        }

        if (customerRepository.findFirstByEmailIgnoreCase(normEmail).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        String cleanIdCard = identityCard == null || identityCard.trim().isEmpty() ? null : identityCard.trim();
        if (cleanIdCard != null && customerRepository.findFirstByIdentityCard(cleanIdCard).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "An account with this Citizen ID / Passport already exists.");
        }

        Customer customer = Customer.builder()
                .accountType("REGISTERED")
                .name(name.trim())
                .email(normEmail)
                .passwordHash(passwordEncoder.encode(password))
                .identityCard(cleanIdCard)
                .address(address == null || address.trim().isEmpty() ? null : address.trim())
                .status("ACTIVE")
                .failedAttempts(0)
                .createdAt(LocalDateTime.now())
                .build();
        customer = customerRepository.save(customer);

        String token = AuthCookieSupport.generateToken();
        sessionService.saveCustomerSession(customer.getCustomerId(), token);
        return new CustomerLoginResult(token, customerMapper.toProfileDto(customer));
    }

    @Transactional
    public CustomerLoginResult googleLogin(String credential, String nonce, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait 10 minutes and try again.");
        }
        if (credential == null || credential.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing Google ID credential token.");
        }
        if (nonce == null || nonce.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing OAuth authentication state (nonce).");
        }
        if (!otpService.consumeNonce(nonce)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired OAuth authentication state.");
        }

        String email;
        try {
            email = googleIdTokenService.verifyAndExtractEmail(credential, nonce).toLowerCase(Locale.ROOT);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Google verification failed: " + ex.getMessage());
        }

        Customer customer = customerRepository.findFirstByEmailIgnoreCase(email).orElse(null);
        if (customer == null) {
            String rawName = email.split("@")[0];
            String cleanName = rawName.replaceAll("\\d", "").replace(".", " ").trim().replaceAll("\\s+", " ");
            customer = Customer.builder()
                    .accountType("REGISTERED")
                    .name(cleanName.isEmpty() ? rawName : cleanName)
                    .email(email)
                    .passwordHash(passwordEncoder.encode(AuthCookieSupport.generateToken()))
                    .status("ACTIVE")
                    .failedAttempts(0)
                    .createdAt(LocalDateTime.now())
                    .build();
            customer = customerRepository.save(customer);
        } else if (!"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your Google-linked customer account is inactive.");
        } else {
            customer.setFailedAttempts(0);
            customer.setLockedUntil(null);
            customerRepository.save(customer);
        }

        String token = AuthCookieSupport.generateToken();
        sessionService.saveCustomerSession(customer.getCustomerId(), token);
        return new CustomerLoginResult(token, customerMapper.toProfileDto(customer));
    }

    @Transactional(readOnly = true)
    public String sendForgotPasswordOtp(String email, String identifier, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many password recovery requests. Please wait 10 minutes before retrying.");
        }
        String rawId = (email != null && !email.trim().isEmpty()) ? email : identifier;
        if (rawId == null || rawId.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email is required.");
        }
        String normEmail = rawId.trim().toLowerCase(Locale.ROOT);
        Customer customer = customerRepository.findFirstByEmailIgnoreCase(normEmail)
                .filter(c -> c.getEmail() != null && !c.getEmail().trim().isEmpty())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Customer account with specified email not found."));

        String targetEmail = customer.getEmail().trim().toLowerCase(Locale.ROOT);
        String otp = String.valueOf(100_000 + OTP_RANDOM.nextInt(900_000));
        if (!mailService.sendCustomerResetOtp(targetEmail, customer.getName(), otp)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OTP email could not be sent. Check SMTP configuration and try again.");
        }
        otpService.storeOtp(RESET_OTP_SCOPE, targetEmail, otp);
        return targetEmail;
    }

    public String verifyForgotOtp(String email, String otp, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many verification attempts. Please wait 10 minutes.");
        }
        if (email == null || email.trim().isEmpty() || otp == null || otp.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email and OTP are required.");
        }
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (otpService.verifyAndConsumeOtp(RESET_OTP_SCOPE, normEmail, otp.trim())
                != RedisOtpService.VerifyResult.VALID) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired OTP code.");
        }
        String resetToken = UUID.randomUUID().toString().replace("-", "");
        otpService.storeResetToken(RESET_OTP_SCOPE, normEmail, resetToken);
        return resetToken;
    }

    @Transactional
    public void resetPassword(String email, String token, String newPassword) {
        if (email == null || email.trim().isEmpty()
                || token == null || token.trim().isEmpty()
                || newPassword == null || newPassword.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "All fields are required.");
        }
        if (newPassword.trim().length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!otpService.verifyResetToken(RESET_OTP_SCOPE, normEmail, token.trim())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired password reset token.");
        }

        Customer customer = customerRepository.findFirstByEmailIgnoreCase(normEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Customer account not found."));
        customer.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        customer.setFailedAttempts(0);
        customer.setLockedUntil(null);
        customerRepository.save(customer);

        otpService.invalidateResetToken(RESET_OTP_SCOPE, normEmail);
        sessionService.revokeAllCustomerSessions(customer.getCustomerId());
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessionService.invalidateCustomerSession(token);
        }
    }

    private void recordFailedAttempt(String identifier, LocalDateTime now) {
        List<Customer> candidates = customerRepository.findAllByEmailIgnoreCase(identifier);
        if (candidates.size() != 1) {
            return;
        }
        Customer customer = candidates.get(0);
        int attempts = (customer.getFailedAttempts() == null ? 0 : customer.getFailedAttempts()) + 1;
        customer.setFailedAttempts(attempts);
        int maxAttempts = systemConfigService.getIntValue("LOGIN_MAX_FAILED_ATTEMPTS", 5, 1);
        long lockoutMinutes = systemConfigService.getLongValue("LOGIN_LOCKOUT_MINUTES", 10L, 1L);
        if (attempts >= maxAttempts) {
            customer.setLockedUntil(now.plusMinutes(lockoutMinutes));
        }
        customerRepository.save(customer);
    }
}
