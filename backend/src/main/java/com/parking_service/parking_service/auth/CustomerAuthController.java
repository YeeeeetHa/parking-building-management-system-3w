package com.parking_service.parking_service.auth;

import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer authentication endpoints under {@code /api/v1/auth/customer/*}.
 */
@RestController
@RequestMapping("/api/v1/auth/customer")
@RequiredArgsConstructor
public class CustomerAuthController {

    private final CustomerAuthService customerAuthService;
    private final AppProperties appProperties;

    @GetMapping("/google")
    public Map<String, Object> googleConfig() {
        return customerAuthService.googleConfig();
    }

    @GetMapping("/nonce")
    public Map<String, Object> nonce() {
        return ApiResponses.ok("nonce", customerAuthService.issueNonce());
    }

    @GetMapping({"/me", ""})
    public Map<String, Object> me(HttpServletRequest request) {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.CUST_AUTH_COOKIE);
        return ApiResponses.ok("customer", customerAuthService.getCurrentCustomer(token));
    }

    @PostMapping("/login")
    public Map<String, Object> login(
            @FlexiblePayload CustomerLoginRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        String identifier = (payload.identifier() != null && !payload.identifier().isEmpty())
                ? payload.identifier()
                : payload.email();
        CustomerAuthService.CustomerLoginResult result = customerAuthService.login(
                identifier,
                payload.password(),
                AuthCookieSupport.resolveClientIp(request));
        setCustomerCookie(request, response, result.token());
        return ApiResponses.ok(
                "token", result.token(),
                "access_token", result.token(),
                "customer", result.customer());
    }

    @PostMapping("/register/otp")
    public Map<String, Object> sendRegisterOtp(
            @FlexiblePayload RegisterOtpRequest payload,
            HttpServletRequest request) {
        String email = customerAuthService.sendRegisterOtp(
                payload.name(),
                payload.email(),
                AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok(
                "message", "Verification code sent to your email.",
                "email", email);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @FlexiblePayload RegisterRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        CustomerAuthService.CustomerLoginResult result = customerAuthService.register(
                payload.name(),
                payload.email(),
                payload.password(),
                payload.identityCard(),
                payload.address(),
                payload.otp(),
                AuthCookieSupport.resolveClientIp(request));
        setCustomerCookie(request, response, result.token());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponses.ok(
                "message", "Account registered successfully.",
                "token", result.token(),
                "access_token", result.token(),
                "customer", result.customer(),
                "outstandingFeeBlocked", Boolean.FALSE));
    }

    @PostMapping("/google")
    public Map<String, Object> googleLogin(
            @FlexiblePayload GoogleLoginRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        CustomerAuthService.CustomerLoginResult result = customerAuthService.googleLogin(
                payload.credential(),
                payload.nonce(),
                AuthCookieSupport.resolveClientIp(request));
        setCustomerCookie(request, response, result.token());
        return ApiResponses.ok(
                "token", result.token(),
                "access_token", result.token(),
                "customer", result.customer(),
                "outstandingFeeBlocked", Boolean.FALSE);
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(
            @FlexiblePayload ForgotPasswordRequest payload,
            HttpServletRequest request) {
        String targetEmail = customerAuthService.sendForgotPasswordOtp(
                payload.email(),
                payload.identifier(),
                AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok(
                "message", "OTP sent to your email.",
                "email", targetEmail);
    }

    @PostMapping("/verify-otp")
    public Map<String, Object> verifyOtp(
            @FlexiblePayload VerifyOtpRequest payload,
            HttpServletRequest request) {
        String resetToken = customerAuthService.verifyForgotOtp(
                payload.email(),
                payload.otp(),
                AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("reset_token", resetToken);
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@FlexiblePayload ResetPasswordRequest payload) {
        customerAuthService.resetPassword(payload.email(), payload.token(), payload.newPassword());
        return ApiResponses.ok("message", "Password reset successfully. You can now sign in.");
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.CUST_AUTH_COOKIE);
        customerAuthService.logout(token);
        AuthCookieSupport.clearAuthCookie(
                request,
                response,
                AuthCookieSupport.CUST_AUTH_COOKIE,
                "Strict",
                appProperties.getAuth().isCookieSecure());
        return ApiResponses.ok("message", "Logged out successfully.");
    }

    private void setCustomerCookie(HttpServletRequest request, HttpServletResponse response, String token) {
        AuthCookieSupport.addAuthCookie(
                request,
                response,
                AuthCookieSupport.CUST_AUTH_COOKIE,
                token,
                appProperties.getAuth().getSessionTtl(),
                "Strict",
                appProperties.getAuth().isCookieSecure());
    }

    public record CustomerLoginRequest(String identifier, String email, String password) {
    }

    public record RegisterOtpRequest(String name, String email) {
    }

    public record RegisterRequest(
            String name,
            String email,
            String password,
            String identityCard,
            String address,
            String otp) {
    }

    public record GoogleLoginRequest(String credential, String nonce) {
    }

    public record ForgotPasswordRequest(String email, String identifier) {
    }

    public record VerifyOtpRequest(String email, String otp) {
    }

    public record ResetPasswordRequest(String email, String token, String newPassword) {
    }
}
