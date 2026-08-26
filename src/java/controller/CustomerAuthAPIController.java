/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package controller;

import controller.payment.PaymentSupport;
import dao.CustomerJpaController;
import dao.BookingJpaController;
import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistRecord;
import dto.Booking;
import dto.Building;
import dto.Customer;
import dto.Floor;
import dto.Parkingarea;
import dto.Parkingslot;
import dto.Refundexception;
import utils.CustomerSessionManager;
import utils.GoogleIdTokenVerifier;
import utils.InputValidator;
import utils.JpaFactory;
import constants.ParkingConstants;
import utils.PasswordUtils;
import utils.RateLimiter;
import utils.TokenProvider;

import java.io.IOException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Scanner;
import java.util.UUID;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.util.Locale;

import utils.GmailNotifier;
import utils.OtpStore;

/**
 * Handles all customer authentication endpoints including registration, traditional email/phone login,
 * direct Google (Gmail) OAuth sign-in, profile retrieval (/me), and logout.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/customer/auth/login — authenticate via email/phone and password</li>
 *   <li>POST /api/v1/customer/auth/register — sign up a new customer account</li>
 *   <li>POST /api/v1/customer/auth/google — sign in or auto-register using Google OAuth ID token</li>
 *   <li>POST /api/v1/customer/auth/logout — terminate session token and clear cookie</li>
 *   <li>GET /api/v1/customer/auth/me — return profile of authenticated customer</li>
 *   <li>GET /api/v1/customer/auth/google — check if Google OAuth is configured</li>
 * </ul>
 * </p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "CustomerAuthAPIController", urlPatterns = { "/api/v1/customer/auth/*" })
@javax.servlet.annotation.MultipartConfig(
    fileSizeThreshold = 1024 * 1024 * 2,  // 2MB
    maxFileSize = 1024 * 1024 * 10,       // 10MB
    maxRequestSize = 1024 * 1024 * 50     // 50MB
)
public class CustomerAuthAPIController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String CUST_AUTH_COOKIE = "SP_CUST_AUTH";

    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final BlacklistJpaController blacklistDao = JpaFactory.getBlacklistController();
    private final CustomerSessionManager sessionStore = CustomerSessionManager.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        if (pathInfo.equals("/google")) {
            try {
                String clientId = configuredClientId();
                response.getWriter().write("{\"enabled\":" + !clientId.isEmpty()
                        + ",\"clientId\":\"" + escape(clientId) + "\"}");
            } catch (Exception exception) {
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load Google configuration.");
            }
            return;
        }

        // Provide cryptographic nonce for secure OAuth state validation
        if (pathInfo.equals("/nonce")) {
            String nonce = UUID.randomUUID().toString().replace("-", "");
            OtpStore.store("nonce:" + nonce, "valid", 600);
            response.getWriter().write("{\"success\":true,\"nonce\":\"" + escape(nonce) + "\"}");
            return;
        }

        if (pathInfo.equals("/bookings")) {
            handleCustomerBookings(request, response);
            return;
        }

        if (pathInfo.equals("/vehicles")) {
            handleCustomerVehicles(request, response);
            return;
        }

        if (pathInfo.equals("/notifications")) {
            handleCustomerNotifications(request, response);
            return;
        }

        if (pathInfo.equals("/me") || pathInfo.isEmpty()) {
            String token = extractToken(request);
            Integer customerId = sessionStore.getCustomerIdByToken(token);
            if (customerId == null) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
                return;
            }
            sessionStore.touchToken(token);
            Customer cust = customerDao.findCustomer(customerId);
            if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
                return;
            }
            response.getWriter().write("{\"success\":true,\"customer\":" + customerToJson(cust) + "}");
            return;
        }

        writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown endpoint.");
    }

    /** Returns bookings belonging to the currently authenticated customer. */
    private void handleCustomerBookings(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = extractToken(request);
        Integer customerId = sessionStore.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        sessionStore.touchToken(token);
        Customer customer = customerDao.findCustomer(customerId);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        try {
            List<Booking> bookings = bookingDao.findBookingsForCustomerAccount(
                    customerId, customer.getEmail());
            StringBuilder json = new StringBuilder("{\"success\":true,\"bookings\":[");
            for (int index = 0; index < bookings.size(); index++) {
                if (index > 0) json.append(',');
                appendCustomerBookingJson(json, bookings.get(index));
            }
            json.append("]}");
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to load customer bookings", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load your bookings.");
        }
    }

    private void appendCustomerBookingJson(StringBuilder json, Booking booking) {
        json.append('{');
        json.append("\"bookingId\":").append(booking.getBookingId()).append(',');
        json.append("\"slotCode\":\"").append(escape(
                booking.getSlotId() == null ? "" : booking.getSlotId().getSlotCode())).append("\",");
        json.append("\"areaCode\":\"").append(escape(slotAreaCode(booking))).append("\",");
        json.append("\"floorName\":\"").append(escape(slotFloorName(booking))).append("\",");
        json.append("\"buildingName\":\"").append(escape(slotBuildingName(booking))).append("\",");
        json.append("\"vehicleTypeName\":\"").append(escape(
                booking.getVehicleTypeId() == null ? "" : booking.getVehicleTypeId().getTypeName())).append("\",");
        json.append("\"licensePlate\":\"").append(escape(booking.getLicensePlate())).append("\",");
        json.append("\"targetTime\":\"").append(escape(formatBookingDate(booking.getTargetTime()))).append("\",");
        json.append("\"departureTime\":\"").append(escape(formatBookingDate(booking.getDepartureTime()))).append("\",");
        json.append("\"createdAt\":\"").append(escape(formatBookingDate(booking.getCreatedAt()))).append("\",");
        json.append("\"status\":\"").append(escape(booking.getStatus())).append("\",");
        json.append("\"bookingType\":\"").append(escape(resolveBookingType(booking))).append("\",");
        json.append("\"sourceType\":\"").append(escape(booking.getSourceType() != null ? booking.getSourceType() : "ONLINE")).append("\",");
        json.append("\"paymentMethod\":\"").append(escape(booking.getPaymentMethod())).append("\"");
        json.append('}');
    }

    private String resolveBookingType(Booking booking) {
        String source = booking.getSourceType();
        if (source != null && !source.trim().isEmpty()) {
            String clean = source.trim().toUpperCase();
            if (clean.equals("MONTHLY_PASS") || clean.equals("ACCOUNT_LINKED")
                    || clean.equals("WALK_IN") || clean.equals("GUEST")) {
                return clean;
            }
            if (clean.equals("STAFF") || clean.equals("WALKIN")) return "WALK_IN";
        }
        if (booking.getCustomer() != null) return "ACCOUNT_LINKED";
        if (booking.getCreatedByStaff() != null) return "WALK_IN";
        return "GUEST";
    }

    private String slotAreaCode(Booking booking) {
        try {
            Parkingslot slot = booking.getSlotId();
            return (slot == null || slot.getAreaId() == null) ? "" : slot.getAreaId().getAreaCode();
        } catch (Exception ignored) {
            return "";
        }
    }

    private String slotFloorName(Booking booking) {
        try {
            Parkingslot slot = booking.getSlotId();
            if (slot == null || slot.getAreaId() == null) return "";
            Floor floor = slot.getAreaId().getFloorId();
            if (floor == null) return "";
            String name = floor.getName();
            return (name != null && !name.trim().isEmpty()) ? name
                    : (floor.getFloorCode() == null ? "" : floor.getFloorCode());
        } catch (Exception ignored) {
            return "";
        }
    }

    private String slotBuildingName(Booking booking) {
        try {
            Parkingslot slot = booking.getSlotId();
            if (slot == null || slot.getAreaId() == null) return "";
            Floor floor = slot.getAreaId().getFloorId();
            if (floor == null) return "";
            Building building = floor.getBuildingId();
            return building == null ? "" : building.getName();
        } catch (Exception ignored) {
            return "";
        }
    }

    private String formatBookingDate(Date value) {
        return value == null ? "" : new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss").format(value);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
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
        } else if (pathInfo.equals("/send-register-otp")) {
            handleSendRegisterOtp(request, response, body);
        } else if (pathInfo.equals("/send-change-email-otp")) {
            handleSendChangeEmailOtp(request, response, body);
        } else if (pathInfo.equals("/google") || pathInfo.equals("/google-login")) {
            handleGoogleLogin(request, response, body);
        } else if (pathInfo.equals("/forgot-password")) {
            handleForgotPassword(request, response, body);
        } else if (pathInfo.equals("/verify-otp")) {
            handleVerifyOtp(request, response, body);
        } else if (pathInfo.equals("/reset-password")) {
            handleResetPassword(request, response, body);
        } else if (pathInfo.equals("/profile")) {
            handleUpdateProfile(request, response, body);
        } else if (pathInfo.equals("/password")) {
            handleChangePassword(request, response, body);
        } else if (pathInfo.equals("/logout")) {
            handleLogout(request, response);
        } else if (pathInfo.equals("/vehicles")) {
            handleRegisterVehicle(request, response, body);
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown auth action.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        String body = "";
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        if (pathInfo.equals("/password") || pathInfo.equals("/profile")) {
            if (extractParam(request, body, "oldPassword") != null || pathInfo.equals("/password")) {
                handleChangePassword(request, response, body);
            } else {
                handleUpdateProfile(request, response, body);
            }
        } else if (pathInfo.equals("/vehicles")) {
            handleUpdateVehicle(request, response, body);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        if (pathInfo.equals("/vehicles")) {
            handleDeleteVehicle(request, response);
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown DELETE endpoint.");
        }
    }

    private void handleLogin(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many login attempts. Please wait 10 minutes and try again.\"}");
            return;
        }

        String identifier = extractParam(request, body, "identifier");
        if (identifier == null || identifier.isEmpty()) {
            identifier = extractParam(request, body, "email");
        }
        String password = extractParam(request, body, "password");

        if (identifier == null || password == null || identifier.trim().isEmpty() || password.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Please enter your email and password.");
            return;
        }

        Customer cust = customerDao.verifyCredentials(identifier, password);
        if (cust != null) {
            customerDao.resetFailedAttempts(cust);
            String token = TokenProvider.generateNewToken();
            sessionStore.saveToken(cust.getCustomerId(), token);
            setAuthCookie(request, response, token, ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS);
            response.getWriter().write("{\"success\":true,\"token\":\"" + escape(token) + "\",\"access_token\":\"" + escape(token) + "\",\"customer\":" + customerToJson(cust) + "}");
            return;
        }

        String status = customerDao.getStatusForValidCredentials(identifier, password);
        if ("LOCKED".equalsIgnoreCase(status)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is temporarily locked due to failed attempts. Try again in 10 minutes.");
        } else if ("INACTIVE".equalsIgnoreCase(status) || "SUSPENDED".equalsIgnoreCase(status)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Your customer account has been suspended or deactivated.");
        } else {
            customerDao.recordFailedLoginAttempt(identifier);
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid email or password.");
        }
    }

    private void handleRegister(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many registration attempts. Please wait 10 minutes and try again.\"}");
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
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Please provide a valid name, email, and password (at least 6 characters).");
            return;
        }

        String otp = extractParam(request, body, "otp");
        if (otp == null || otp.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Verification code (OTP) is required.");
            return;
        }

        OtpStore.VerifyResult otpResult = OtpStore.verify("reg:" + email.trim().toLowerCase(), otp.trim());
        if (otpResult == OtpStore.VerifyResult.EXPIRED) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Verification code has expired. Please request a new code.");
            return;
        } else if (otpResult != OtpStore.VerifyResult.VALID) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid verification code.");
            return;
        }

        // Security verification (math CAPTCHA) for new account creation
        if (PaymentSupport.captchaEnabled()
                && !utils.CaptchaStore.getInstance().verifyCaptcha(captchaToken, captchaAnswer)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Security verification failed. Please solve the math question and try again.");
            return;
        }

        email = email.trim().toLowerCase();
        if (customerDao.findByEmail(email) != null) {
            writeError(response, HttpServletResponse.SC_CONFLICT, "An account with this email already exists.");
            return;
        }

        if (identityCard != null && !identityCard.trim().isEmpty()) {
            Customer existingId = customerDao.findByIdentityCard(identityCard.trim());
            if (existingId != null) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "An account with this Citizen ID / Passport already exists.");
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
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"message\":\"Account registered successfully.\",\"token\":\"" + escape(token) + "\",\"access_token\":\"" + escape(token) + "\",\"customer\":" + customerToJson(cust) + financialRestrictionJson(email, null) + "}");
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Registration failed: " + ex.getMessage());
        }
    }

    private void handleSendRegisterOtp(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many attempts. Please wait 10 minutes.\"}");
            return;
        }

        String name = extractParam(request, body, "name");
        String email = extractParam(request, body, "email");

        if (email == null || email.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Email is required.");
            return;
        }
        email = email.trim().toLowerCase();

        if (customerDao.findByEmail(email) != null) {
            writeError(response, HttpServletResponse.SC_CONFLICT, "An account with this email already exists.");
            return;
        }

        String displayName = (name == null || name.trim().isEmpty()) ? "there" : name.trim();
        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Registration OTP issued for " + email);

        if (!GmailNotifier.sendCustomerRegisterOtp(email, displayName, otp)) {
            writeError(response, HttpServletResponse.SC_OK, "Verification email could not be sent. Check SMTP settings.");
            return;
        }

        OtpStore.store("reg:" + email, otp, 300);
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write("{\"success\":true,\"message\":\"Verification code sent to your email.\",\"email\":\"" + escape(email) + "\"}");
    }

    private void handleSendChangeEmailOtp(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many attempts. Please wait 10 minutes.\"}");
            return;
        }

        String token = extractToken(request);
        Integer customerId = token != null ? sessionStore.getCustomerIdByToken(token) : null;
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        Customer cust = customerDao.findCustomer(customerId);
        if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String newEmail = extractParam(request, body, "email");
        if (newEmail == null || newEmail.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "New email address is required.");
            return;
        }
        newEmail = newEmail.trim().toLowerCase();

        if (newEmail.equals(cust.getEmail().trim().toLowerCase())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Please enter a different email address.");
            return;
        }

        if (customerDao.findByEmail(newEmail) != null) {
            writeError(response, HttpServletResponse.SC_CONFLICT, "An account with this email already exists.");
            return;
        }

        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Email change OTP issued for customer " + cust.getEmail() + " to new email " + newEmail);

        if (!GmailNotifier.sendCustomerEmailChangeOtp(newEmail, cust.getName(), otp)) {
            writeError(response, HttpServletResponse.SC_OK, "Verification email could not be sent. Check SMTP settings.");
            return;
        }

        OtpStore.store("change-email:" + cust.getEmail().trim().toLowerCase() + ":" + newEmail, otp, 300);
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write("{\"success\":true,\"message\":\"Verification code sent to your new email.\",\"email\":\"" + escape(newEmail) + "\"}");
    }

    private void handleGoogleLogin(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many login attempts. Please wait 10 minutes and try again.\"}");
            return;
        }

        String credential = extractParam(request, body, "credential");
        if (credential == null || credential.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing Google ID credential token.");
            return;
        }
        try {
            // Verify mandatory cryptographic nonce to prevent login replay attacks
            String nonce = extractParam(request, body, "nonce");
            if (nonce == null || nonce.trim().isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing OAuth authentication state (nonce).");
                return;
            }
            if (OtpStore.verify("nonce:" + nonce.trim(), "valid") != OtpStore.VerifyResult.VALID) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired OAuth authentication state.");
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
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "Your Google-linked customer account is inactive.");
                return;
            }

            customerDao.resetFailedAttempts(cust);
            String token = TokenProvider.generateNewToken();
            sessionStore.saveToken(cust.getCustomerId(), token);
            setAuthCookie(request, response, token, ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS);
            response.getWriter().write("{\"success\":true,\"token\":\"" + escape(token) + "\",\"access_token\":\"" + escape(token) + "\",\"customer\":" + customerToJson(cust) + financialRestrictionJson(email, null) + "}");
        } catch (Exception exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Google verification failed: " + exception.getMessage());
        }
    }

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private void handleForgotPassword(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many password recovery requests. Please wait 10 minutes before retrying.\"}");
            return;
        }

        String identifier = extractParam(request, body, "email");
        if (identifier == null || identifier.trim().isEmpty()) {
            identifier = extractParam(request, body, "identifier");
        }
        if (identifier == null || identifier.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Email is required.");
            return;
        }
        identifier = identifier.trim().toLowerCase();

        Customer cust = customerDao.findByEmail(identifier);
        if (cust == null || cust.getEmail() == null || cust.getEmail().trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Customer account with specified email not found.");
            return;
        }

        String targetEmail = cust.getEmail().trim().toLowerCase();
        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Password reset OTP successfully issued for account associated with " + targetEmail);

        if (!GmailNotifier.sendCustomerPasswordResetOtp(targetEmail, cust.getName(), otp)) {
            writeError(response, HttpServletResponse.SC_OK,
                    "OTP email could not be sent. Check SMTP configuration and try again.");
            return;
        }

        OtpStore.store("cust:" + targetEmail, otp, 300);
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write("{\"success\":true,\"message\":\"OTP sent to your email.\",\"email\":\"" + escape(targetEmail) + "\"}");
    }

    private void handleVerifyOtp(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String clientIp = getClientIp(request);
        if (RateLimiter.getInstance().isRateLimited(clientIp, null)) {
            response.setStatus(429);
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many verification attempts. Please wait 10 minutes.\"}");
            return;
        }

        String email = extractParam(request, body, "email");
        String otp = extractParam(request, body, "otp");

        if (email == null || email.trim().isEmpty() || otp == null || otp.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Email and OTP are required.");
            return;
        }
        email = email.trim().toLowerCase();
        otp = otp.trim();

        OtpStore.VerifyResult result = OtpStore.verify("cust:" + email, otp);
        if (result == OtpStore.VerifyResult.VALID) {
            String resetToken = UUID.randomUUID().toString().replace("-", "");
            OtpStore.storeResetToken("cust:" + email, resetToken, 600);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"reset_token\":\"" + escape(resetToken) + "\"}");
        } else if (result == OtpStore.VerifyResult.EXPIRED) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "OTP has expired. Please request a new code.");
        } else {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid OTP code.");
        }
    }

    private void handleResetPassword(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String email = extractParam(request, body, "email");
        String token = extractParam(request, body, "token");
        String newPassword = extractParam(request, body, "newPassword");

        if (email == null || email.trim().isEmpty() || token == null || token.trim().isEmpty() || newPassword == null || newPassword.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "All fields are required.");
            return;
        }
        email = email.trim().toLowerCase();
        token = token.trim();
        newPassword = newPassword.trim();

        if (newPassword.length() < 6) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Password must be at least 6 characters.");
            return;
        }

        if (!OtpStore.verifyResetToken("cust:" + email, token)) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired password reset token.");
            return;
        }

        Customer cust = customerDao.findByEmail(email);
        if (cust == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Customer account not found.");
            return;
        }

        try {
            cust.setPasswordHash(PasswordUtils.hash(newPassword));
            cust.setFailedAttempts(0);
            customerDao.edit(cust);
            OtpStore.invalidateResetToken("cust:" + email);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"message\":\"Password reset successfully. You can now sign in.\"}");
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to reset password: " + ex.getMessage());
        }
    }

    private void handleUpdateProfile(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String token = extractToken(request);
        Integer customerId = token != null ? sessionStore.getCustomerIdByToken(token) : null;
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        Customer cust = customerDao.findCustomer(customerId);
        if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String name = extractParam(request, body, "name");
        String email = extractParam(request, body, "email");
        String identityCard = extractParam(request, body, "identityCard");
        String address = extractParam(request, body, "address");

        if (name != null && name.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Name cannot be empty.");
            return;
        }
        if (email != null && email.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Email cannot be empty.");
            return;
        }

        if (email != null) {
            String cleanEmail = email.trim().toLowerCase();
            if (!cleanEmail.equals(cust.getEmail().trim().toLowerCase())) {
                String otp = extractParam(request, body, "otp");
                if (otp == null || otp.trim().isEmpty()) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Verification code (OTP) is required to change your email address.");
                    return;
                }

                OtpStore.VerifyResult otpResult = OtpStore.verify("change-email:" + cust.getEmail().trim().toLowerCase() + ":" + cleanEmail, otp.trim());
                if (otpResult == OtpStore.VerifyResult.EXPIRED) {
                    writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Verification code has expired. Please request a new code.");
                    return;
                } else if (otpResult != OtpStore.VerifyResult.VALID) {
                    writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid verification code.");
                    return;
                }
            }

            Customer existing = customerDao.findByEmail(cleanEmail);
            if (existing != null && !existing.getCustomerId().equals(cust.getCustomerId())) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "An account with this email already exists.");
                return;
            }
            cust.setEmail(cleanEmail);
        }

        if (name != null) cust.setName(name.trim());
        if (identityCard != null && !identityCard.trim().isEmpty()) {
            String cleanId = identityCard.trim();
            if (!cleanId.equals(cust.getIdentityCard())) {
                Customer existingId = customerDao.findByIdentityCard(cleanId);
                if (existingId != null && !existingId.getCustomerId().equals(cust.getCustomerId())) {
                    writeError(response, HttpServletResponse.SC_CONFLICT, "An account with this Citizen ID / Passport already exists.");
                    return;
                }
            }
            cust.setIdentityCard(cleanId);
        } else if (identityCard != null) {
            cust.setIdentityCard(null);
        }
        if (address != null) cust.setAddress(address.trim());

        try {
            customerDao.edit(cust);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"message\":\"Profile updated successfully.\",\"customer\":" + customerToJson(cust) + "}");
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to update profile: " + ex.getMessage());
        }
    }

    private void handleChangePassword(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String token = extractToken(request);
        Integer customerId = token != null ? sessionStore.getCustomerIdByToken(token) : null;
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        Customer cust = customerDao.findCustomer(customerId);
        if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String oldPassword = extractParam(request, body, "oldPassword");
        String newPassword = extractParam(request, body, "newPassword");
        String confirmPassword = extractParam(request, body, "confirmPassword");

        if (oldPassword == null || oldPassword.trim().isEmpty() ||
            newPassword == null || newPassword.trim().isEmpty() ||
            confirmPassword == null || confirmPassword.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "All password fields are required.");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "New password and confirmation do not match.");
            return;
        }

        if (newPassword.trim().length() < 6) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "New password must be at least 6 characters.");
            return;
        }

        String storedHash = cust.getPasswordHash();
        if (storedHash == null || !PasswordUtils.verify(oldPassword.trim(), storedHash.trim())) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Current password is incorrect.");
            return;
        }

        try {
            cust.setPasswordHash(PasswordUtils.hash(newPassword.trim()));
            customerDao.edit(cust);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"message\":\"Password changed successfully.\"}");
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to change password: " + ex.getMessage());
        }
    }

    private void handleLogout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = extractToken(request);
        if (token != null) {
            sessionStore.invalidateToken(token);
        }
        setAuthCookie(request, response, "", 0);
        response.getWriter().write("{\"success\":true,\"message\":\"Logged out successfully.\"}");
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private String configuredClientId() {
        String clientId = getServletContext().getInitParameter(ParkingConstants.GOOGLE_CLIENT_ID_VAR);
        return clientId == null || clientId.trim().isEmpty()
                ? GoogleIdTokenVerifier.configuredClientId() : clientId.trim();
    }

    private String extractParam(HttpServletRequest request, String jsonBody, String key) {
        String val = request.getParameter(key);
        if (val != null && !val.isEmpty()) return val;
        String jsonVal = extractJsonValue(jsonBody, key);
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

    private String extractJsonValue(String json, String key) {
        if (json == null || json.isEmpty()) return null;
        String pattern = "\"" + key + "\"\\s*:\\s*\"([^\"]+)\"";
        java.util.regex.Pattern r = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = r.matcher(json);
        if (m.find()) return m.group(1);
        // try integer/boolean unquoted
        pattern = "\"" + key + "\"\\s*:\\s*([0-9a-zA-Z._-]+)";
        r = java.util.regex.Pattern.compile(pattern);
        m = r.matcher(json);
        if (m.find()) return m.group(1);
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

    private String customerToJson(Customer cust) {
        if (cust == null) return "null";
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"customerId\":").append(cust.getCustomerId());
        sb.append(",\"name\":\"").append(escape(cust.getName())).append("\"");
        sb.append(",\"email\":\"").append(escape(cust.getEmail())).append("\"");
        sb.append(",\"identityCard\":\"").append(escape(cust.getIdentityCard())).append("\"");
        sb.append(",\"address\":\"").append(escape(cust.getAddress())).append("\"");
        sb.append(",\"status\":\"").append(escape(cust.getStatus())).append("\"");
        sb.append("}");
        return sb.toString();
    }

    /** Appends the friendly registration warning without blocking account creation. */
    private String financialRestrictionJson(String email, String licensePlate) {
        BlacklistRecord match;
        try {
            match = blacklistDao.findFinancialMatch(email, licensePlate);
        } catch (RuntimeException exception) {
            // The account has already been persisted at this point; a warning
            // lookup failure must not turn a successful registration into 500.
            log("Unable to check financial restriction after registration", exception);
            return ",\"outstandingFeeBlocked\":false";
        }
        if (match == null) return ",\"outstandingFeeBlocked\":false";
        return ",\"outstandingFeeBlocked\":true"
                + ",\"warningCode\":\"OUTSTANDING_PARKING_FEE\""
                + ",\"warning\":\"You have an outstanding unpaid parking fee - "
                + "please settle it to continue booking.\""
                + ",\"debtId\":" + match.getSourceDebtId();
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escape(message) + "\"}");
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }
    private void handleCustomerVehicles(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = extractToken(request);
        Integer customerId = sessionStore.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        sessionStore.touchToken(token);
        Customer customer = customerDao.findCustomer(customerId);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        try {
            List<dto.Vehicle> vehicles = JpaFactory.getVehicleController().findByCustomerId(customerId);
            StringBuilder json = new StringBuilder("{\"success\":true,\"vehicles\":[");
            for (int index = 0; index < vehicles.size(); index++) {
                if (index > 0) json.append(',');
                 dto.Vehicle v = vehicles.get(index);
                 boolean approved = service.VehicleService.getInstance().isPlateApproved(v.getLicensePlate());
                 json.append("{\"vehicleId\":").append(v.getVehicleId())
                     .append(",\"licensePlate\":\"").append(escape(v.getLicensePlate()))
                     .append("\",\"vehicleTypeId\":").append(v.getVehicleTypeId().getVehicleTypeId())
                     .append(",\"vehicleTypeName\":\"").append(escape(v.getVehicleTypeId().getTypeName()))
                     .append("\",\"model\":\"").append(escape(v.getModel()))
                     .append("\",\"color\":\"").append(escape(v.getColor()))
                     .append("\",\"registrationCard\":\"").append(v.getRegistrationCard() != null ? escape(v.getRegistrationCard()) : "")
                     .append("\",\"createdAt\":\"").append(escape(formatBookingDate(v.getCreatedAt())))
                     .append("\",\"approved\":").append(approved)
                     .append("}");
            }
            json.append("]}");
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to load customer vehicles", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to load registered vehicles.");
        }
    }

    private void handleRegisterVehicle(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String token = extractToken(request);
        Integer customerId = sessionStore.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        sessionStore.touchToken(token);
        Customer owner = customerDao.findCustomer(customerId);
        if (owner == null || !"ACTIVE".equalsIgnoreCase(owner.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String licensePlate = extractParam(request, body, "licensePlate");
        String vehicleTypeIdStr = extractParam(request, body, "vehicleTypeId");
        String model = extractParam(request, body, "model");
        String color = extractParam(request, body, "color");
        String tempDocId = extractParam(request, body, "tempDocId");

        if (licensePlate == null || licensePlate.trim().isEmpty() || vehicleTypeIdStr == null || vehicleTypeIdStr.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing required plate or vehicle type parameter.");
            return;
        }

        String upperPlate = licensePlate.trim().toUpperCase();
        BlacklistRecord financialRestriction = blacklistDao.findFinancialMatch(
                owner.getEmail(), licensePlate);
        if (financialRestriction != null) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write("{\"success\":false,\"errorCode\":\"OUTSTANDING_PARKING_FEE\","
                    + "\"message\":\"You have an outstanding unpaid parking fee — please settle it to continue booking.\","
                    + "\"debtId\":" + financialRestriction.getSourceDebtId() + "}");
            return;
        }
        boolean isTempPlate = upperPlate.startsWith("T") || upperPlate.startsWith("TEMP");
        // Prevent duplicate registration for the same customer
        String normalizedPlate = utils.InputValidator.normalizePlate(licensePlate);
        boolean alreadyExists = false;
        try {
            java.util.List<dto.Vehicle> list = JpaFactory.getVehicleController().findByCustomerId(customerId);
            for (dto.Vehicle v : list) {
                String norm = utils.InputValidator.normalizePlate(v.getLicensePlate());
                if (norm.equals(normalizedPlate)) {
                    alreadyExists = true;
                    break;
                }
            }
        } catch (Exception ignored) {}

        if (alreadyExists) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"This vehicle is already registered under your account.\"}");
            return;
        }

        // Check if the plate is registered to someone else (ownership conflict / transfer)
        boolean isConflict = false;
        try {
            javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
            try {
                java.util.List<dto.Vehicle> existingList = em.createNativeQuery(
                    "SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1", dto.Vehicle.class)
                    .setParameter(1, normalizedPlate)
                    .getResultList();
                if (!existingList.isEmpty()) {
                    dto.Vehicle v = existingList.get(0);
                    if (v.getCustomerId() != null && !v.getCustomerId().getCustomerId().equals(customerId)) {
                        isConflict = true;
                    }
                }
            } finally {
                em.close();
            }
        } catch (Exception ignored) {}

        String fileRelativePath = null;
        String regCardPath = null;
        String contentType = request.getContentType();
        boolean isMultipart = contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).startsWith("multipart/");

        // Parse required registration card file
        Part regCardPart = null;
        if (isMultipart) {
            try {
                regCardPart = request.getPart("registrationCardFile");
            } catch (Exception ignored) {}
        }
        if (regCardPart == null || regCardPart.getSize() == 0) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Vehicle registration card file is required.");
            return;
        }
        try {
            regCardPath = saveRegistrationCardFile(request, regCardPart, customerId);
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to upload registration card: " + e.getMessage());
            return;
        }
        if (regCardPath == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid registration card file format. Only images and videos are allowed.");
            return;
        }

        // Process temporary doc file if applicable
        if (isTempPlate || isConflict) {
            Part filePart = null;
            if (isMultipart) {
                try {
                    filePart = request.getPart("tempDocFile");
                } catch (Exception ignored) {}
            }
            if (filePart == null || filePart.getSize() == 0) {
                if (isConflict) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write("{\"success\":false,\"errorCode\":\"OWNERSHIP_CONFLICT_PROOF_REQUIRED\",\"message\":\"This license plate is registered to another account. You must upload proof of new ownership (Sales Contract or Transfer Document) to proceed.\"}");
                } else {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST, "An attachment of your temporary registration document is required.");
                }
                return;
            }
            try {
                fileRelativePath = savePlateApprovalFile(request, filePart, customerId, isConflict);
            } catch (Exception e) {
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to upload document image: " + e.getMessage());
                return;
            }
            if (fileRelativePath == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid file format. Only images and videos are allowed.");
                return;
            }
        }

        String docInfo = "";
        if (tempDocId != null && !tempDocId.trim().isEmpty()) {
            docInfo = tempDocId.trim();
        }
        if (fileRelativePath != null) {
            if (!docInfo.isEmpty()) {
                docInfo += " ";
            }
            docInfo += "[File: " + fileRelativePath + "]";
        }

        try {
            int vehicleTypeId = Integer.parseInt(vehicleTypeIdStr.trim());
            dto.Vehicle vehicle = service.VehicleService.getInstance().resolveVehicle(licensePlate, vehicleTypeId, owner, docInfo);

            // Update optional details
            javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
            javax.persistence.EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                dto.Vehicle mergedVehicle = em.find(dto.Vehicle.class, vehicle.getVehicleId());
                if (model != null) mergedVehicle.setModel(model.trim());
                if (color != null) mergedVehicle.setColor(color.trim());
                if (regCardPath != null) mergedVehicle.setRegistrationCard(regCardPath);
                em.merge(mergedVehicle);
                
                // If plate is approved, activate any pending monthly passes
                boolean approved = !isConflict && service.VehicleService.getInstance().isPlateApproved(licensePlate);
                if (approved) {
                    String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
                    em.createNativeQuery("UPDATE Monthly_pass SET status = 'ACTIVE' WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1 AND status = 'PENDING_APPROVAL'")
                      .setParameter(1, cleanPlate)
                      .executeUpdate();
                }
                
                tx.commit();
            } catch (Exception e) {
                if (tx.isActive()) tx.rollback();
                e.printStackTrace();
            } finally {
                em.close();
            }

            boolean approved = !isConflict && service.VehicleService.getInstance().isPlateApproved(licensePlate);
            response.getWriter().write("{\"success\":true,\"message\":\"Vehicle registered successfully.\",\"approved\":" + approved + "}");
        } catch (service.VehicleService.VehicleException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"errorCode\":\"" + ex.getCode().toUpperCase() + "\",\"message\":\"" + escape(ex.getMessage()) + "\"}");
        } catch (Exception ex) {
            log("Unable to register vehicle", ex);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to register vehicle.");
        }
    }

    private void handleDeleteVehicle(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = extractToken(request);
        Integer customerId = sessionStore.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        sessionStore.touchToken(token);
        Customer owner = customerDao.findCustomer(customerId);
        if (owner == null || !"ACTIVE".equalsIgnoreCase(owner.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String vehicleIdStr = request.getParameter("vehicleId");
        if (vehicleIdStr == null || vehicleIdStr.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing vehicleId parameter.");
            return;
        }

        try {
            int vehicleId = Integer.parseInt(vehicleIdStr.trim());
            dto.Vehicle vehicle = JpaFactory.getVehicleController().findVehicle(vehicleId);
            if (vehicle == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Vehicle not found.");
                return;
            }

            if (vehicle.getCustomerId() == null || !vehicle.getCustomerId().getCustomerId().equals(customerId)) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "You do not own this vehicle.");
                return;
            }

            // ── Active parking session guard ────────────────
            String checkPlate = utils.InputValidator.normalizePlate(vehicle.getLicensePlate());
            javax.persistence.EntityManager checkEm = JpaFactory.getVehicleController().getEntityManager();
            try {
                List<Object[]> activeSessions = checkEm.createNativeQuery(
                    "SELECT 1 FROM dbo.Ticket t WHERE UPPER(REPLACE(REPLACE(REPLACE(t.license_plate_snapshot, '-', ''), ' ', ''), '.', '')) = ?1 "
                    + "AND LOWER(LTRIM(RTRIM(t.status))) IN ('active', 'checked_in')")
                    .setParameter(1, checkPlate)
                    .setMaxResults(1)
                    .getResultList();
                if (!activeSessions.isEmpty()) {
                    writeError(response, HttpServletResponse.SC_CONFLICT, "Cannot remove vehicle while an active parking session is in progress.");
                    return;
                }
            } finally {
                checkEm.close();
            }

            javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
            javax.persistence.EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                dto.Vehicle mergedVehicle = em.find(dto.Vehicle.class, vehicleId);

                // Log history
                dto.VehicleOwnershipHistory history = new dto.VehicleOwnershipHistory();
                history.setVehicle(mergedVehicle);
                history.setOldCustomer(owner);
                history.setNewCustomer(null);
                history.setChangedAt(new Date());
                history.setNotes("Removed vehicle from registered list in customer dashboard");
                em.persist(history);

                // Deactivate any monthly passes for this vehicle's license plate
                String normalizedPlate = utils.InputValidator.normalizePlate(mergedVehicle.getLicensePlate());
                java.util.List<dto.MonthlyPass> customerPasses = em.createQuery(
                    "SELECT m FROM MonthlyPass m WHERE m.customer.customerId = :cId AND m.status IN ('ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL')", 
                    dto.MonthlyPass.class)
                    .setParameter("cId", customerId)
                    .getResultList();
                
                for (dto.MonthlyPass pass : customerPasses) {
                    String normPassPlate = utils.InputValidator.normalizePlate(pass.getLicensePlate());
                    if (normPassPlate.equals(normalizedPlate)) {
                        pass.setStatus("CANCELLED");
                        pass.setDeactivationReason("Vehicle unlinked/deleted from customer account");
                        em.merge(pass);
                    }
                }

                // Cancel any active bookings for this vehicle's license plate
                java.util.List<dto.Booking> customerBookings = em.createQuery(
                    "SELECT b FROM Booking b WHERE b.customer.customerId = :cId AND b.status IN ('active', 'confirmed', 'pending-approval', 'needs-review')", 
                    dto.Booking.class)
                    .setParameter("cId", customerId)
                    .getResultList();
                
                for (dto.Booking booking : customerBookings) {
                    String normBookingPlate = utils.InputValidator.normalizePlate(booking.getLicensePlate());
                    if (normBookingPlate.equals(normalizedPlate)) {
                        booking.setStatus("cancelled");
                        booking.setCancellationReason("Vehicle unlinked/deleted from customer account");
                        
                        // Release slot if reserved by this booking
                        if (booking.getSlotId() != null && "reserved".equalsIgnoreCase(booking.getSlotId().getStatus())) {
                            booking.getSlotId().setStatus("Empty");
                            em.merge(booking.getSlotId());
                        }
                        
                        // Cancel any unused tickets for the booking
                        em.createQuery(constants.SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                                .setParameter("bookingId", booking.getBookingId())
                                .executeUpdate();
                        
                        em.merge(booking);
                    }
                }

                mergedVehicle.setCustomerId(null);
                em.merge(mergedVehicle);

                tx.commit();
                response.getWriter().write("{\"success\":true,\"message\":\"Vehicle successfully removed.\"}");
            } catch (Exception ex) {
                if (tx.isActive()) tx.rollback();
                throw ex;
            } finally {
                em.close();
            }
        } catch (Exception ex) {
            log("Unable to delete/unlink vehicle", ex);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to remove vehicle.");
        }
    }

    private void handleUpdateVehicle(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String token = extractToken(request);
        Integer customerId = sessionStore.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        sessionStore.touchToken(token);
        Customer owner = customerDao.findCustomer(customerId);
        if (owner == null || !"ACTIVE".equalsIgnoreCase(owner.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        String vehicleIdStr = extractParam(request, body, "vehicleId");
        String licensePlate = extractParam(request, body, "licensePlate");
        String model = extractParam(request, body, "model");
        String color = extractParam(request, body, "color");

        if (vehicleIdStr == null || vehicleIdStr.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing vehicleId parameter.");
            return;
        }

        try {
            int vehicleId = Integer.parseInt(vehicleIdStr.trim());
            dto.Vehicle vehicle = JpaFactory.getVehicleController().findVehicle(vehicleId);
            if (vehicle == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Vehicle not found.");
                return;
            }

            if (vehicle.getCustomerId() == null || !vehicle.getCustomerId().getCustomerId().equals(customerId)) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "You do not own this vehicle.");
                return;
            }

            // Check if plate has changed
            boolean plateChanged = false;
            if (licensePlate != null && !licensePlate.trim().isEmpty()) {
                String normOld = utils.InputValidator.normalizePlate(vehicle.getLicensePlate());
                String normNew = utils.InputValidator.normalizePlate(licensePlate);
                if (!normOld.equals(normNew)) {
                    plateChanged = true;
                }
            }

            javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
            javax.persistence.EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();

                dto.Vehicle mergedVehicle = em.find(dto.Vehicle.class, vehicleId);
                
                if (plateChanged) {
                    // Check duplicate for this customer
                    String normalizedNewPlate = utils.InputValidator.normalizePlate(licensePlate);
                    java.util.List<dto.Vehicle> list = JpaFactory.getVehicleController().findByCustomerId(customerId);
                    boolean alreadyExists = false;
                    for (dto.Vehicle v : list) {
                        if (!v.getVehicleId().equals(vehicleId) && utils.InputValidator.normalizePlate(v.getLicensePlate()).equals(normalizedNewPlate)) {
                            alreadyExists = true;
                            break;
                        }
                    }
                    if (alreadyExists) {
                        writeError(response, HttpServletResponse.SC_BAD_REQUEST, "This vehicle is already registered under your account.");
                        tx.rollback();
                        return;
                    }

                    // 1. Unlink the old vehicle
                    // Deactivate any monthly passes for the old vehicle's license plate
                    String normalizedOldPlate = utils.InputValidator.normalizePlate(mergedVehicle.getLicensePlate());
                    java.util.List<dto.MonthlyPass> customerPasses = em.createQuery(
                        "SELECT m FROM MonthlyPass m WHERE m.customer.customerId = :cId AND m.status IN ('ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL')", 
                        dto.MonthlyPass.class)
                        .setParameter("cId", customerId)
                        .getResultList();
                    
                    for (dto.MonthlyPass pass : customerPasses) {
                        String normPassPlate = utils.InputValidator.normalizePlate(pass.getLicensePlate());
                        if (normPassPlate.equals(normalizedOldPlate)) {
                            pass.setStatus("CANCELLED");
                            pass.setDeactivationReason("Vehicle unlinked/deleted from customer account");
                            em.merge(pass);
                        }
                    }

                    // Cancel any active bookings for the old vehicle's license plate
                    java.util.List<dto.Booking> customerBookings = em.createQuery(
                        "SELECT b FROM Booking b WHERE b.customer.customerId = :cId AND b.status IN ('active', 'confirmed', 'pending-approval', 'needs-review')", 
                        dto.Booking.class)
                        .setParameter("cId", customerId)
                        .getResultList();
                    
                    for (dto.Booking booking : customerBookings) {
                        String normBookingPlate = utils.InputValidator.normalizePlate(booking.getLicensePlate());
                        if (normBookingPlate.equals(normalizedOldPlate)) {
                            booking.setStatus("cancelled");
                            booking.setCancellationReason("Vehicle unlinked/deleted from customer account during plate edit");
                            
                            // Release slot if reserved by this booking
                            if (booking.getSlotId() != null && "reserved".equalsIgnoreCase(booking.getSlotId().getStatus())) {
                                booking.getSlotId().setStatus("Empty");
                                em.merge(booking.getSlotId());
                            }
                            
                            // Cancel any unused tickets for the booking
                            em.createQuery(constants.SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                                    .setParameter("bookingId", booking.getBookingId())
                                    .executeUpdate();
                            
                            em.merge(booking);
                        }
                    }

                    // Log history of removing the old vehicle
                    dto.VehicleOwnershipHistory history = new dto.VehicleOwnershipHistory();
                    history.setVehicle(mergedVehicle);
                    history.setOldCustomer(owner);
                    history.setNewCustomer(null);
                    history.setChangedAt(new Date());
                    history.setNotes("Removed vehicle from registered list during plate edit");
                    em.persist(history);

                    mergedVehicle.setCustomerId(null);
                    em.merge(mergedVehicle);

                    // 2. Resolve the new vehicle (this handles checking type mismatch, claiming, and ownership conflicts!)
                    int vehicleTypeId = vehicle.getVehicleTypeId().getVehicleTypeId();
                    dto.Vehicle resolvedVehicle = service.VehicleService.getInstance().resolveVehicle(em, licensePlate, vehicleTypeId, owner, null);
                    
                    // 3. Update the newly resolved vehicle with the model/color/etc.
                    dto.Vehicle mergedNewVehicle = em.find(dto.Vehicle.class, resolvedVehicle.getVehicleId());
                    if (model != null) mergedNewVehicle.setModel(model.trim());
                    if (color != null) mergedNewVehicle.setColor(color.trim());
                    em.merge(mergedNewVehicle);

                    // If new plate is approved, activate any pending monthly passes
                    boolean approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
                    if (approved) {
                        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
                        em.createNativeQuery("UPDATE Monthly_pass SET status = 'ACTIVE' WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1 AND status = 'PENDING_APPROVAL'")
                          .setParameter(1, cleanPlate)
                          .executeUpdate();
                    }
                } else {
                    // Just update model and color of the existing vehicle
                    if (model != null) mergedVehicle.setModel(model.trim());
                    if (color != null) mergedVehicle.setColor(color.trim());
                    em.merge(mergedVehicle);
                }

                boolean approved = service.VehicleService.getInstance().isPlateApproved(licensePlate != null && !licensePlate.trim().isEmpty() ? licensePlate : mergedVehicle.getLicensePlate());
                tx.commit();
                response.getWriter().write("{\"success\":true,\"message\":\"Vehicle details updated successfully.\",\"approved\":" + approved + "}");
            } catch (service.VehicleService.VehicleException ex) {
                if (tx.isActive()) tx.rollback();
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"" + ex.getCode().toUpperCase() + "\",\"message\":\"" + escape(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                if (tx.isActive()) tx.rollback();
                throw ex;
            } finally {
                em.close();
            }
        } catch (Exception ex) {
            log("Unable to update vehicle details", ex);
            Throwable t = ex;
            while (t.getCause() != null) {
                t = t.getCause();
            }
            String msg = t.getMessage();
            if (msg != null && (msg.contains("UQ_Vehicle_Plate") || msg.contains("duplicate key"))) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "This vehicle plate is already registered to another owner.");
            } else {
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to update vehicle details: " + ex.getMessage());
            }
        }
    }

    private void handleCustomerNotifications(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = extractToken(request);
        Integer customerId = sessionStore.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return;
        }
        sessionStore.touchToken(token);
        Customer customer = customerDao.findCustomer(customerId);
        if (customer == null || !"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Account is disabled or no longer exists.");
            return;
        }

        try {
            javax.persistence.EntityManager em = JpaFactory.getCustomerController().getEntityManager();
            List<Refundexception> list = em.createQuery(
                "SELECT r FROM Refundexception r WHERE r.customerEmail = :email AND (r.exceptionType = 'PLATE_APPROVAL' OR r.exceptionType = 'OWNERSHIP_CONFLICT') ORDER BY r.createdAt DESC", 
                Refundexception.class)
                .setParameter("email", customer.getEmail())
                .getResultList();

            // Also get disputes filed by other customers on this customer's vehicles (as original owner)
            List<dto.Vehicle> myVehicles = em.createQuery("SELECT v FROM Vehicle v WHERE v.customerId.customerId = :cId", dto.Vehicle.class)
                .setParameter("cId", customerId)
                .getResultList();
            List<Refundexception> originalOwnerDisputes = new java.util.ArrayList<>();
            if (!myVehicles.isEmpty()) {
                List<String> myNormalizedPlates = new java.util.ArrayList<>();
                for (dto.Vehicle v : myVehicles) {
                    myNormalizedPlates.add(utils.InputValidator.normalizePlate(v.getLicensePlate()));
                }
                
                List<Refundexception> allPendingDisputes = em.createQuery(
                    "SELECT r FROM Refundexception r WHERE r.exceptionType = 'OWNERSHIP_CONFLICT' AND r.status = 'pending_review'", 
                    Refundexception.class)
                    .getResultList();
                for (Refundexception r : allPendingDisputes) {
                    if (r.getLicensePlate() != null) {
                        String norm = utils.InputValidator.normalizePlate(r.getLicensePlate());
                        if (myNormalizedPlates.contains(norm)) {
                            originalOwnerDisputes.add(r);
                        }
                    }
                }
            }

            StringBuilder json = new StringBuilder("{\"success\":true,\"notifications\":[");
            int totalIndex = 0;
            
            // Serialize claimant notifications
            for (int index = 0; index < list.size(); index++) {
                Refundexception ex = list.get(index);
                if (totalIndex > 0) json.append(',');
                json.append('{');
                json.append("\"id\":\"plate-approval-").append(ex.getRefundExceptionId()).append("\",");
                
                String type = "warning";
                boolean isDispute = "OWNERSHIP_CONFLICT".equals(ex.getExceptionType());
                String title = isDispute ? "Vehicle Dispute Pending" : "Special Plate Pending";
                String message = isDispute 
                    ? "Your ownership dispute for license plate " + ex.getLicensePlate() + " is waiting for Manager approval."
                    : "Your special temporary license plate " + ex.getLicensePlate() + " is waiting for Manager approval.";
                
                String status = ex.getStatus() != null ? ex.getStatus().trim().toLowerCase() : "";
                if ("resolved".equals(status) || "approved".equals(status)) {
                    type = "success";
                    title = isDispute ? "Vehicle Dispute Approved" : "Special Plate Approved";
                    message = isDispute
                        ? "Your ownership dispute for license plate " + ex.getLicensePlate() + " has been approved by the Manager."
                        : "Your special temporary license plate " + ex.getLicensePlate() + " has been approved by the Manager.";
                } else if ("rejected".equals(status)) {
                    type = "danger";
                    title = isDispute ? "Vehicle Dispute Rejected" : "Special Plate Rejected";
                    message = isDispute
                        ? "Your ownership dispute for license plate " + ex.getLicensePlate() + " was rejected by the Manager."
                        : "Your special temporary license plate " + ex.getLicensePlate() + " was rejected by the Manager.";
                    if (ex.getStaffNote() != null && !ex.getStaffNote().trim().isEmpty()) {
                        message += " Reason: " + ex.getStaffNote().trim();
                    }
                }
                
                json.append("\"type\":\"").append(type).append("\",");
                json.append("\"title\":\"").append(escape(title)).append("\",");
                json.append("\"message\":\"").append(escape(message)).append("\",");
                json.append("\"licensePlate\":\"").append(escape(ex.getLicensePlate())).append("\",");
                json.append("\"status\":\"").append(escape(status)).append("\",");
                json.append("\"isOriginalOwnerNotice\":false");
                json.append('}');
                totalIndex++;
            }

            // Serialize original owner notifications
            for (int index = 0; index < originalOwnerDisputes.size(); index++) {
                Refundexception ex = originalOwnerDisputes.get(index);
                if (totalIndex > 0) json.append(',');
                json.append('{');
                json.append("\"id\":\"original-owner-dispute-").append(ex.getRefundExceptionId()).append("\",");
                json.append("\"type\":\"danger\",");
                json.append("\"title\":\"").append("License Plate Dispute Notice").append("\",");
                String message = "Another customer has filed an ownership dispute for your vehicle with license plate " + ex.getLicensePlate() + ". An administrator is reviewing this request.";
                json.append("\"message\":\"").append(escape(message)).append("\",");
                json.append("\"licensePlate\":\"").append(escape(ex.getLicensePlate())).append("\",");
                json.append("\"status\":\"pending_review\",");
                json.append("\"isOriginalOwnerNotice\":true");
                json.append('}');
                totalIndex++;
            }

            json.append("]}");
            em.close();
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to load customer notifications", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to load notifications.");
        }
    }

    private String savePlateApprovalFile(HttpServletRequest request, Part part, int customerId, boolean isConflict) throws IOException {
        String disposition = part.getHeader("content-disposition");
        String submittedFileName = null;
        if (disposition != null) {
            for (String token : disposition.split(";")) {
                token = token.trim();
                if (token.startsWith("filename")) {
                    String name = token.substring(token.indexOf('=') + 1).trim();
                    submittedFileName = name.replaceAll("^\"|\"$", "");
                    break;
                }
            }
        }
        if (submittedFileName == null || submittedFileName.isEmpty()) {
            return null;
        }

        // Validate MIME type
        String mimeType = part.getContentType();
        if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/") && !mimeType.equalsIgnoreCase("application/pdf"))) {
            return null;
        }

        // Ensure directories exist
        String relativeDir = "/uploads/plate_approval/" + customerId;
        String uploadRoot = request.getServletContext().getRealPath(relativeDir);
        java.io.File dir = new java.io.File(uploadRoot);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // Generate unique filename with prefix differentiating conflict/transfer vs temporary plate
        String ext = "";
        int dotIdx = submittedFileName.lastIndexOf('.');
        if (dotIdx >= 0) ext = submittedFileName.substring(dotIdx);
        String prefix = isConflict ? "transfer_" : "temp_";
        String uniqueName = prefix + java.util.UUID.randomUUID().toString() + ext;

        // Copy file
        java.io.File destFile = new java.io.File(dir, uniqueName);
        java.nio.file.Path destPath = destFile.toPath();
        java.nio.file.Files.copy(part.getInputStream(), destPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        return relativeDir + "/" + uniqueName;
    }

    private String saveRegistrationCardFile(HttpServletRequest request, Part part, int customerId) throws IOException {
        String disposition = part.getHeader("content-disposition");
        String submittedFileName = null;
        if (disposition != null) {
            for (String token : disposition.split(";")) {
                token = token.trim();
                if (token.startsWith("filename")) {
                    String name = token.substring(token.indexOf('=') + 1).trim();
                    submittedFileName = name.replaceAll("^\"|\"$", "");
                    break;
                }
            }
        }
        if (submittedFileName == null || submittedFileName.isEmpty()) {
            return null;
        }

        // Validate MIME type
        String mimeType = part.getContentType();
        if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/") && !mimeType.equalsIgnoreCase("application/pdf"))) {
            return null;
        }

        // Ensure directories exist
        String relativeDir = "/uploads/registration_cards/" + customerId;
        String uploadRoot = request.getServletContext().getRealPath(relativeDir);
        java.io.File dir = new java.io.File(uploadRoot);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // Generate unique filename
        String ext = "";
        int dotIdx = submittedFileName.lastIndexOf('.');
        if (dotIdx >= 0) ext = submittedFileName.substring(dotIdx);
        String uniqueName = "reg_card_" + java.util.UUID.randomUUID().toString() + ext;

        // Copy file
        java.io.File destFile = new java.io.File(dir, uniqueName);
        java.nio.file.Path destPath = destFile.toPath();
        java.nio.file.Files.copy(part.getInputStream(), destPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        return relativeDir + "/" + uniqueName;
    }
}
