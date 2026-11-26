package com.parking_service.parking_service.auth;

import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff authentication endpoints under {@code /api/v1/auth/staff/*}.
 */
@RestController
@RequestMapping("/api/v1/auth/staff")
@RequiredArgsConstructor
public class StaffAuthController {

    private final StaffAuthService staffAuthService;
    private final AppProperties appProperties;

    @PostMapping("/login")
    public Map<String, Object> login(
            @FlexiblePayload LoginRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        String ip = AuthCookieSupport.resolveClientIp(request);
        StaffAuthService.StaffLoginResult result = staffAuthService.login(payload.name(), payload.password(), ip);
        AuthCookieSupport.addAuthCookie(
                request,
                response,
                AuthCookieSupport.STAFF_AUTH_COOKIE,
                result.accessToken(),
                appProperties.getAuth().getSessionTtl(),
                "Strict",
                appProperties.getAuth().isCookieSecure());
        return ApiResponses.ok(
                "access_token", result.accessToken(),
                "staff_id", result.staffId(),
                "name", result.name(),
                "role", result.role());
    }

    @GetMapping("/google")
    public Map<String, Object> googleConfig() {
        return staffAuthService.googleConfig();
    }

    @PostMapping("/google")
    public Map<String, Object> googleLogin(
            @FlexiblePayload GoogleRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        StaffAuthService.StaffLoginResult result = staffAuthService.googleLogin(payload.credential());
        AuthCookieSupport.addAuthCookie(
                request,
                response,
                AuthCookieSupport.STAFF_AUTH_COOKIE,
                result.accessToken(),
                appProperties.getAuth().getSessionTtl(),
                "Lax",
                appProperties.getAuth().isCookieSecure());
        return ApiResponses.ok(
                "access_token", result.accessToken(),
                "staff_id", result.staffId(),
                "name", result.name(),
                "role", result.role());
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.STAFF_AUTH_COOKIE);
        staffAuthService.logout(token);
        AuthCookieSupport.clearAuthCookie(
                request,
                response,
                AuthCookieSupport.STAFF_AUTH_COOKIE,
                "Lax",
                appProperties.getAuth().isCookieSecure());
        return ApiResponses.ok();
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(HttpServletRequest request, HttpServletResponse response) {
        String currentToken = AuthCookieSupport.resolveToken(request, AuthCookieSupport.STAFF_AUTH_COOKIE);
        Map<String, Object> refreshed = staffAuthService.refresh(currentToken);
        String newToken = (String) refreshed.get("access_token");
        AuthCookieSupport.addAuthCookie(
                request,
                response,
                AuthCookieSupport.STAFF_AUTH_COOKIE,
                newToken,
                appProperties.getAuth().getSessionTtl(),
                "Lax",
                appProperties.getAuth().isCookieSecure());
        return ApiResponses.ok(
                "access_token", newToken,
                "staff_id", refreshed.get("staff_id"));
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(@FlexiblePayload ForgotPasswordRequest payload) {
        staffAuthService.sendForgotPasswordOtp(payload.name(), payload.email());
        return ApiResponses.ok("message", "OTP sent.");
    }

    @PostMapping("/verify-otp")
    public Map<String, Object> verifyOtp(@FlexiblePayload VerifyOtpRequest payload) {
        String resetToken = staffAuthService.verifyOtp(payload.email(), payload.otp());
        return ApiResponses.ok("reset_token", resetToken);
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@FlexiblePayload ResetPasswordRequest payload) {
        staffAuthService.resetPassword(payload.email(), payload.token(), payload.newPassword());
        return ApiResponses.ok("message", "Password updated successfully.");
    }

    public record LoginRequest(String name, String password) {
    }

    public record GoogleRequest(String credential) {
    }

    public record ForgotPasswordRequest(String name, String email) {
    }

    public record VerifyOtpRequest(String email, String otp) {
    }

    public record ResetPasswordRequest(String email, String token, String newPassword) {
    }
}
