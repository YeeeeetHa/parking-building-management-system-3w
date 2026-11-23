/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package controller;

import controller.payment.PaymentSupport;
import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistRecord;
import dao.CustomerJpaController;
import dto.Customer;
import utils.CustomerSessionManager;
import utils.GoogleIdTokenVerifier;
import utils.JpaFactory;
import utils.JsonResponse;
import constants.ParkingConstants;
import utils.PasswordUtils;
import utils.RateLimiter;
import utils.TokenProvider;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.UUID;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.GmailNotifier;
import utils.OtpStore;

/**
 * Handles all customer authentication endpoints including registration, traditional email/phone login,
 * direct Google OAuth sign-in, current session identity (/me), password recovery, and logout.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/customer/login — authenticate via email and password</li>
 *   <li>POST /api/v1/auth/customer/register — sign up a new customer account</li>
 *   <li>POST /api/v1/auth/customer/register/otp — send email OTP for registration</li>
 *   <li>POST /api/v1/auth/customer/google — sign in or auto-register using Google OAuth ID token</li>
 *   <li>POST /api/v1/auth/customer/forgot-password — send password reset OTP</li>
 *   <li>POST /api/v1/auth/customer/verify-otp — verify password reset OTP</li>
 *   <li>POST /api/v1/auth/customer/reset-password — update password with reset token</li>
 *   <li>POST /api/v1/auth/customer/logout — terminate session token and clear cookie</li>
 *   <li>GET  /api/v1/auth/customer/me — return profile of authenticated customer</li>
 *   <li>GET  /api/v1/auth/customer/google — check if Google OAuth is configured</li>
 *   <li>GET  /api/v1/auth/customer/nonce — issue cryptographic OAuth state nonce</li>
 * </ul>
 * </p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "CustomerAuthAPIController", urlPatterns = { "/api/v1/auth/customer/*" })
public class CustomerAuthAPIController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String CUST_AUTH_COOKIE = "SP_CUST_AUTH";

    private final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);
    private final BlacklistJpaController blacklistDao = JpaFactory.get(BlacklistJpaController.class);
    private final CustomerSessionManager sessionStore = CustomerSessionManager.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        if (pathInfo.equals("/google")) {
            try {
                String clientId = configuredClientId();
                JsonResponse.send(response, JsonResponse.obj(
                        "enabled", !clientId.isEmpty(),
                        "clientId", JsonResponse.str(clientId)));
            } catch (Exception exception) {
                JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to load Google configuration.");
            }
            return;
        }

        // Provide cryptographic nonce for secure OAuth state validation
        if (pathInfo.equals("/nonce")) {
            String nonce = UUID.randomUUID().toString().replace("-", "");
            OtpStore.store("nonce:" + nonce, "valid", 600);
            JsonResponse.ok(response, "nonce", nonce);
            return;
        }

        if (pathInfo.equals("/me") || pathInfo.isEmpty()) {
            String token = extractToken(request);
            Integer customerId = sessionStore.getCustomerIdByToken(token);
            if (customerId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
                return;
            }
            sessionStore.touchToken(token);
            Customer cust = customerDao.findCustomer(customerId);
            if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                        "Account is disabled or no longer exists.");
                return;
            }
            JsonResponse.ok(response, "customer", customerPayload(cust));
            return;
        }

        JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown endpoint.");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        String contentType = request.getContentType();
        boolean isMultipart = contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/");

        // Read body once for JSON fallback (only if not multipart)
        String body = "";
        if (!isMultipart) {
            try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
                body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
            }
        }

        if (pathInfo.equals("/login")) {
            handleLogin(request, response, body);
        } else if (pathInfo.equals("/register")) {
            handleRegister(request, response, body);
        } else if (pathInfo.equals("/register/otp")) {
            handleSendRegisterOtp(request, response, body);
        } else if (pathInfo.equals("/google")) {
            handleGoogleLogin(request, response, body);
        } else if (pathInfo.equals("/forgot-password")) {
            handleForgotPassword(request, response, body);
        } else if (pathInfo.equals("/verify-otp")) {
            handleVerifyOtp(request, response, body);
        } else if (pathInfo.equals("/reset-password")) {
            handleResetPassword(request, response, body);
        } else if (pathInfo.equals("/logout")) {
            handleLogout(request, response);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown auth action.");
        }
    }

    private void handleLogin(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait 10 minutes and try again.");
            return;
        }

        String identifier = extractParam(request, body, "identifier");
        if (identifier == null || identifier.isEmpty()) {
            identifier = extractParam(request, body, "email");
        }
        String password = extractParam(request, body, "password");

        if (identifier == null || password == null || identifier.trim().isEmpty() || password.isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Please enter your email and password.");
            return;
        }

        Customer cust = customerDao.verifyCredentials(identifier, password);
        if (cust != null) {
            customerDao.resetFailedAttempts(cust);
            String token = TokenProvider.generateNewToken();
            sessionStore.saveToken(cust.getCustomerId(), token);
            setAuthCookie(request, response, token, ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS);
            JsonResponse.ok(response, "token", token, "access_token", token,
                    "customer", customerPayload(cust));
            return;
        }

        String status = customerDao.getStatusForValidCredentials(identifier, password);
        if ("LOCKED".equalsIgnoreCase(status)) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Account is temporarily locked due to failed attempts. Try again in 10 minutes.");
        } else if ("INACTIVE".equalsIgnoreCase(status) || "SUSPENDED".equalsIgnoreCase(status)) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Your customer account has been suspended or deactivated.");
        } else {
            customerDao.recordFailedLoginAttempt(identifier);
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid email or password.");
        }
    }

    private void handleRegister(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many registration attempts. Please wait 10 minutes and try again.");
            return;
        }

        String name = extractParam(request, body, "name");
        String email = extractParam(request, body, "email");
        String password = extractParam(request, body, "password");
        String identityCard = extractParam(request, body, "identityCard");
        String address = extractParam(request, body, "address");
        String captchaToken = extractParam(request, body, "captchaToken");
        String captchaAnswer = extractParam(request, body, "captchaAnswer");

        if (name == null || name.trim().isEmpty() || email == null || email.trim().isEmpty() ||
            password == null || password.trim().length() < 6) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Please provide a valid name, email, and password (at least 6 characters).");
            return;
        }

        String otp = extractParam(request, body, "otp");
        if (otp == null || otp.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Verification code (OTP) is required.");
            return;
        }

        OtpStore.VerifyResult otpResult = OtpStore.verify("reg:" + email.trim().toLowerCase(), otp.trim());
        if (otpResult == OtpStore.VerifyResult.EXPIRED) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Verification code has expired. Please request a new code.");
            return;
        } else if (otpResult != OtpStore.VerifyResult.VALID) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid verification code.");
            return;
        }

        // Security verification (math CAPTCHA) for new account creation
        if (PaymentSupport.captchaEnabled()
                && !utils.CaptchaStore.getInstance().verifyCaptcha(captchaToken, captchaAnswer)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Security verification failed. Please solve the math question and try again.");
            return;
        }

        email = email.trim().toLowerCase();
        if (customerDao.findByEmail(email) != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "An account with this email already exists.");
            return;
        }

        if (identityCard != null && !identityCard.trim().isEmpty()) {
            Customer existingId = customerDao.findByIdentityCard(identityCard.trim());
            if (existingId != null) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "An account with this Citizen ID / Passport already exists.");
                return;
            }
        }

        try {
            Customer cust = new Customer();
            cust.setName(name.trim());
            cust.setEmail(email);
            cust.setPasswordHash(PasswordUtils.hash(password));
            cust.setIdentityCard(identityCard == null || identityCard.trim().isEmpty() ? null : identityCard.trim());
            cust.setAddress(address == null || address.trim().isEmpty() ? null : address.trim());
            cust.setStatus("ACTIVE");
            cust.setCreatedAt(new Date());
            cust.setFailedAttempts(0);

            customerDao.create(cust);

            String token = TokenProvider.generateNewToken();
            sessionStore.saveToken(cust.getCustomerId(), token);
            setAuthCookie(request, response, token, ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS);
            Map<String, Object> respBody = JsonResponse.obj(
                    "success", Boolean.TRUE, "message", "Account registered successfully.",
                    "token", token, "access_token", token, "customer", customerPayload(cust));
            putFinancialRestriction(respBody, email, null);
            JsonResponse.send(response, HttpServletResponse.SC_CREATED, respBody);
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Registration failed: " + ex.getMessage());
        }
    }

    private void handleSendRegisterOtp(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
            return;
        }

        String name = extractParam(request, body, "name");
        String email = extractParam(request, body, "email");

        if (email == null || email.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Email is required.");
            return;
        }
        email = email.trim().toLowerCase();

        if (customerDao.findByEmail(email) != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "An account with this email already exists.");
            return;
        }

        String displayName = (name == null || name.trim().isEmpty()) ? "there" : name.trim();
        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Registration OTP issued for " + email);

        if (!GmailNotifier.sendCustomerRegisterOtp(email, displayName, otp)) {
            JsonResponse.error(response, HttpServletResponse.SC_OK,
                    "Verification email could not be sent. Check SMTP settings.");
            return;
        }

        OtpStore.store("reg:" + email, otp, 300);
        JsonResponse.ok(response, "message", "Verification code sent to your email.", "email", email);
    }

    private void handleGoogleLogin(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts. Please wait 10 minutes and try again.");
            return;
        }

        String credential = extractParam(request, body, "credential");
        if (credential == null || credential.isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Missing Google ID credential token.");
            return;
        }
        try {
            // Verify mandatory cryptographic nonce to prevent login replay attacks
            String nonce = extractParam(request, body, "nonce");
            if (nonce == null || nonce.trim().isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Missing OAuth authentication state (nonce).");
                return;
            }
            if (OtpStore.verify("nonce:" + nonce.trim(), "valid") != OtpStore.VerifyResult.VALID) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Invalid or expired OAuth authentication state.");
                return;
            }
            GoogleIdTokenVerifier.VerifiedIdentity identity = GoogleIdTokenVerifier.verify(credential, configuredClientId(), nonce);
            String email = identity.getEmail().trim().toLowerCase();
            Customer cust = customerDao.findByEmail(email);

            if (cust == null) {
                // Just-In-Time automatic customer account creation via verified Gmail
                cust = new Customer();
                String rawGoogleName = email.split("@")[0];
                String googleName = rawGoogleName.replaceAll("\\d", "").replace(".", " ").trim().replaceAll("\\s+", " ");
                cust.setName(googleName.isEmpty() ? rawGoogleName : googleName);
                cust.setEmail(email);
                cust.setPasswordHash(PasswordUtils.hash(TokenProvider.generateNewToken())); // Random secure hash for OAuth user
                cust.setStatus("ACTIVE");
                cust.setCreatedAt(new Date());
                cust.setFailedAttempts(0);
                customerDao.create(cust);
            } else if (!"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                        "Your Google-linked customer account is inactive.");
                return;
            }

            customerDao.resetFailedAttempts(cust);
            String token = TokenProvider.generateNewToken();
            sessionStore.saveToken(cust.getCustomerId(), token);
            setAuthCookie(request, response, token, ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS);
            Map<String, Object> respBody = JsonResponse.obj(
                    "success", Boolean.TRUE, "token", token, "access_token", token,
                    "customer", customerPayload(cust));
            putFinancialRestriction(respBody, email, null);
            JsonResponse.send(response, respBody);
        } catch (Exception exception) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Google verification failed: " + exception.getMessage());
        }
    }

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private void handleForgotPassword(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many password recovery requests. Please wait 10 minutes before retrying.");
            return;
        }

        String identifier = extractParam(request, body, "email");
        if (identifier == null || identifier.trim().isEmpty()) {
            identifier = extractParam(request, body, "identifier");
        }
        if (identifier == null || identifier.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Email is required.");
            return;
        }
        identifier = identifier.trim().toLowerCase();

        Customer cust = customerDao.findByEmail(identifier);
        if (cust == null || cust.getEmail() == null || cust.getEmail().trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                    "Customer account with specified email not found.");
            return;
        }

        String targetEmail = cust.getEmail().trim().toLowerCase();
        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Password reset OTP successfully issued for account associated with " + targetEmail);

        if (!GmailNotifier.sendCustomerPasswordResetOtp(targetEmail, cust.getName(), otp)) {
            JsonResponse.error(response, HttpServletResponse.SC_OK,
                    "OTP email could not be sent. Check SMTP configuration and try again.");
            return;
        }

        OtpStore.store("cust:" + targetEmail, otp, 300);
        JsonResponse.ok(response, "message", "OTP sent to your email.", "email", targetEmail);
    }

    private void handleVerifyOtp(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many verification attempts. Please wait 10 minutes.");
            return;
        }

        String email = extractParam(request, body, "email");
        String otp = extractParam(request, body, "otp");

        if (email == null || email.trim().isEmpty() || otp == null || otp.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Email and OTP are required.");
            return;
        }
        email = email.trim().toLowerCase();
        otp = otp.trim();

        OtpStore.VerifyResult result = OtpStore.verify("cust:" + email, otp);
        if (result == OtpStore.VerifyResult.VALID) {
            String resetToken = UUID.randomUUID().toString().replace("-", "");
            OtpStore.storeResetToken("cust:" + email, resetToken, 600);
            JsonResponse.ok(response, "reset_token", resetToken);
        } else if (result == OtpStore.VerifyResult.EXPIRED) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "OTP has expired. Please request a new code.");
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid OTP code.");
        }
    }

    private void handleResetPassword(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String email = extractParam(request, body, "email");
        String token = extractParam(request, body, "token");
        String newPassword = extractParam(request, body, "newPassword");

        if (email == null || email.trim().isEmpty() || token == null || token.trim().isEmpty() || newPassword == null || newPassword.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "All fields are required.");
            return;
        }
        email = email.trim().toLowerCase();
        token = token.trim();
        newPassword = newPassword.trim();

        if (newPassword.length() < 6) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Password must be at least 6 characters.");
            return;
        }

        if (!OtpStore.verifyResetToken("cust:" + email, token)) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid or expired password reset token.");
            return;
        }

        Customer cust = customerDao.findByEmail(email);
        if (cust == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Customer account not found.");
            return;
        }

        try {
            cust.setPasswordHash(PasswordUtils.hash(newPassword));
            cust.setFailedAttempts(0);
            customerDao.edit(cust);
            OtpStore.invalidateResetToken("cust:" + email);
            JsonResponse.ok(response, "message", "Password reset successfully. You can now sign in.");
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to reset password: " + ex.getMessage());
        }
    }

    private void handleLogout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = extractToken(request);
        if (token != null) {
            sessionStore.invalidateToken(token);
        }
        setAuthCookie(request, response, "", 0);
        JsonResponse.ok(response, "message", "Logged out successfully.");
    }

    @Override protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }

    private String configuredClientId() {
        String clientId = getServletContext().getInitParameter(ParkingConstants.GOOGLE_CLIENT_ID_VAR);
        return clientId == null || clientId.trim().isEmpty()
                ? GoogleIdTokenVerifier.configuredClientId() : clientId.trim();
    }

    private String extractParam(HttpServletRequest request, String jsonBody, String key) {
        String val = request.getParameter(key);
        if (val != null && !val.isEmpty()) return val;
        String jsonVal = JsonResponse.jsonString(jsonBody, key);
        if (jsonVal != null && !jsonVal.isEmpty()) return jsonVal;
        if (jsonBody != null && jsonBody.contains(key + "=")) {
            for (String pair : jsonBody.split("&")) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2 && parts[0].equals(key)) {
                    try {
                        return java.net.URLDecoder.decode(parts[1], "UTF-8");
                    } catch (Exception ignored) {}
                }
            }
        }
        return null;
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (CUST_AUTH_COOKIE.equals(c.getName())) {
                    return c.getValue();
                }
            }
        }
        return null;
    }

    private void setAuthCookie(HttpServletRequest request, HttpServletResponse response, String token, int maxAge) {
        String path = request.getContextPath();
        path = path == null || path.isEmpty() ? "/" : path;
        String cookie = CUST_AUTH_COOKIE + "=" + token + "; Path=" + path
                + "; Max-Age=" + maxAge + "; HttpOnly; SameSite=Strict";
        response.addHeader("Set-Cookie", request.isSecure() ? cookie + "; Secure" : cookie);
    }

    private Map<String, Object> customerPayload(Customer cust) {
        if (cust == null) return null;
        return JsonResponse.obj(
                "customerId", cust.getCustomerId(), "name", JsonResponse.str(cust.getName()),
                "email", JsonResponse.str(cust.getEmail()), "identityCard", JsonResponse.str(cust.getIdentityCard()),
                "address", JsonResponse.str(cust.getAddress()), "status", JsonResponse.str(cust.getStatus()));
    }

    /** Appends the friendly registration warning without blocking account creation. */
    private void putFinancialRestriction(Map<String, Object> body, String email, String licensePlate) {
        BlacklistRecord match;
        try {
            match = blacklistDao.findFinancialMatch(email, licensePlate);
        } catch (RuntimeException exception) {
            // The account has already been persisted at this point; a warning
            // lookup failure must not turn a successful registration into 500.
            log("Unable to check financial restriction after registration", exception);
            body.put("outstandingFeeBlocked", Boolean.FALSE);
            return;
        }
        if (match == null) {
            body.put("outstandingFeeBlocked", Boolean.FALSE);
            return;
        }
        body.put("outstandingFeeBlocked", Boolean.TRUE);
        body.put("warningCode", "OUTSTANDING_PARKING_FEE");
        body.put("warning", "You have an outstanding unpaid parking fee - please settle it to continue booking.");
        body.put("debtId", match.getSourceDebtId());
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
