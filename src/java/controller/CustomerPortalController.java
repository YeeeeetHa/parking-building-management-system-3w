package controller;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import dao.CustomerJpaController;
import dto.Customer;
import utils.GmailNotifier;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.OtpStore;
import utils.PasswordUtils;
import utils.RateLimiter;

/**
 * CustomerPortalController — authenticated customer portal APIs under {@code /api/v1/customer/*}.
 *
 * <p>Authentication ({@code SP_CUST_AUTH}) is enforced upstream by {@code ApiAuthFilter}.</p>
 *
 * <ul>
 *   <li>{@code GET  /api/v1/customer/profile} — get customer profile</li>
 *   <li>{@code PUT  /api/v1/customer/profile} — update customer profile (email requires OTP)</li>
 *   <li>{@code POST /api/v1/customer/profile/email-otp} — send email-change OTP</li>
 *   <li>{@code PUT  /api/v1/customer/password} — change customer password</li>
 * </ul>
 */
@WebServlet(name = "CustomerPortalController", urlPatterns = {
        "/api/v1/customer/profile",
        "/api/v1/customer/profile/email-otp",
        "/api/v1/customer/password" })
public class CustomerPortalController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/profile".equals(path)) {
            JsonResponse.ok(response, "customer", customerPayload(customer));
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown customer endpoint.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/profile/email-otp".equals(path)) {
            handleSendChangeEmailOtp(request, response, customer);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown customer action.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/profile".equals(path)) {
            handleUpdateProfile(request, response, customer);
        } else if ("/api/v1/customer/password".equals(path)) {
            handleChangePassword(request, response, customer);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown PUT endpoint.");
        }
    }

    private Customer requireActiveCustomer(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return null;
        }
        Customer cust = customerDao.findCustomer(customerId);
        if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Account is disabled or no longer exists.");
            return null;
        }
        return cust;
    }

    // ── Profile & Password ───────────────────────────────────────────────────

    private void handleUpdateProfile(HttpServletRequest request, HttpServletResponse response, Customer cust)
            throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String name = extractParam(request, json, form, "name");
        String email = extractParam(request, json, form, "email");
        String identityCard = extractParam(request, json, form, "identityCard");
        String address = extractParam(request, json, form, "address");

        if (name != null && name.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Name cannot be empty.");
            return;
        }
        if (email != null && email.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Email cannot be empty.");
            return;
        }

        if (email != null) {
            String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
            if (!cleanEmail.equals(cust.getEmail().trim().toLowerCase(Locale.ROOT))) {
                String otp = extractParam(request, json, form, "otp");
                if (otp == null || otp.trim().isEmpty()) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Verification code (OTP) is required to change your email address.");
                    return;
                }
                OtpStore.VerifyResult otpResult = OtpStore.verify(
                        "change-email:" + cust.getEmail().trim().toLowerCase(Locale.ROOT) + ":" + cleanEmail,
                        otp.trim());
                if (otpResult == OtpStore.VerifyResult.EXPIRED) {
                    JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                            "Verification code has expired. Please request a new code.");
                    return;
                } else if (otpResult != OtpStore.VerifyResult.VALID) {
                    JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid verification code.");
                    return;
                }
            }
            Customer existing = customerDao.findByEmail(cleanEmail);
            if (existing != null && !existing.getCustomerId().equals(cust.getCustomerId())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "An account with this email already exists.");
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
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "An account with this Citizen ID / Passport already exists.");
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
            JsonResponse.ok(response, "message", "Profile updated successfully.",
                    "customer", customerPayload(cust));
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update profile: " + ex.getMessage());
        }
    }

    private void handleSendChangeEmailOtp(HttpServletRequest request, HttpServletResponse response, Customer cust)
            throws IOException {
        if (RateLimiter.getInstance().isRateLimited(getClientIp(request), null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
            return;
        }
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String newEmail = extractParam(request, json, form, "email");
        if (newEmail == null || newEmail.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "New email address is required.");
            return;
        }
        newEmail = newEmail.trim().toLowerCase(Locale.ROOT);

        if (newEmail.equals(cust.getEmail().trim().toLowerCase(Locale.ROOT))) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Please enter a different email address.");
            return;
        }
        if (customerDao.findByEmail(newEmail) != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "An account with this email already exists.");
            return;
        }

        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Email change OTP issued for customer " + cust.getEmail() + " to new email " + newEmail);

        if (!GmailNotifier.sendCustomerEmailChangeOtp(newEmail, cust.getName(), otp)) {
            JsonResponse.error(response, HttpServletResponse.SC_OK,
                    "Verification email could not be sent. Check SMTP settings.");
            return;
        }

        OtpStore.store("change-email:" + cust.getEmail().trim().toLowerCase(Locale.ROOT) + ":" + newEmail, otp, 300);
        JsonResponse.ok(response, "message", "Verification code sent to your new email.", "email", newEmail);
    }

    private void handleChangePassword(HttpServletRequest request, HttpServletResponse response, Customer cust)
            throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String oldPassword = extractParam(request, json, form, "oldPassword");
        String newPassword = extractParam(request, json, form, "newPassword");
        String confirmPassword = extractParam(request, json, form, "confirmPassword");

        if (HelperUtils.blank(oldPassword) || HelperUtils.blank(newPassword) || HelperUtils.blank(confirmPassword)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "All password fields are required.");
            return;
        }
        if (!newPassword.equals(confirmPassword)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "New password and confirmation do not match.");
            return;
        }
        if (newPassword.trim().length() < 6) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "New password must be at least 6 characters.");
            return;
        }
        String storedHash = cust.getPasswordHash();
        if (storedHash == null || !PasswordUtils.verify(oldPassword.trim(), storedHash.trim())) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Current password is incorrect.");
            return;
        }

        try {
            cust.setPasswordHash(PasswordUtils.hash(newPassword.trim()));
            customerDao.edit(cust);
            JsonResponse.ok(response, "message", "Password changed successfully.");
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to change password: " + ex.getMessage());
        }
    }

    // ── Shared helpers ───────────────────────────────────────────────────────

    private Map<String, Object> customerPayload(Customer cust) {
        return JsonResponse.obj(
                "customerId", cust.getCustomerId(),
                "name", JsonResponse.str(cust.getName()),
                "email", JsonResponse.str(cust.getEmail()),
                "identityCard", JsonResponse.str(cust.getIdentityCard()),
                "address", JsonResponse.str(cust.getAddress()),
                "status", JsonResponse.str(cust.getStatus()));
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
