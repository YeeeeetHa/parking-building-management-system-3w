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
 * Unified authentication endpoints under {@code /api/v1/auth/**} issuing single {@code SP_AUTH} cookie.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AppProperties appProperties;

    @GetMapping("/google")
    public Map<String, Object> googleConfig() {
        return authService.googleConfig();
    }

    @GetMapping("/nonce")
    public Map<String, Object> nonce() {
        return ApiResponses.ok("nonce", authService.issueNonce());
    }

    @PostMapping("/login")
    public Map<String, Object> login(
            @FlexiblePayload LoginRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        String email = (payload.email() != null && !payload.email().isBlank()) ? payload.email() : payload.name();
        AuthService.AuthResult result = authService.login(
                email, payload.password(), AuthCookieSupport.resolveClientIp(request));
        setAuthCookie(request, response, result.token());
        return authPayload(result);
    }

    @PostMapping("/register/otp")
    public Map<String, Object> sendRegisterOtp(
            @FlexiblePayload RegisterOtpRequest payload,
            HttpServletRequest request) {
        String email = authService.sendRegisterOtp(
                payload.name(),
                payload.email(),
                payload.accountType(),
                AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("message", "Verification code sent to your email.", "email", email);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @FlexiblePayload RegisterRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        AuthService.AuthResult result = authService.register(
                payload.name(),
                payload.email(),
                payload.password(),
                payload.confirmPassword(),
                payload.otp(),
                payload.accountType(),
                payload.identityCard(),
                payload.address(),
                AuthCookieSupport.resolveClientIp(request));
        setAuthCookie(request, response, result.token());
        return ResponseEntity.status(HttpStatus.CREATED).body(authPayload(result));
    }

    @PostMapping("/google")
    public Map<String, Object> googleLogin(
            @FlexiblePayload GoogleLoginRequest payload,
            HttpServletRequest request,
            HttpServletResponse response) {
        String tokenVal = (payload.idToken() != null && !payload.idToken().isBlank())
                ? payload.idToken()
                : payload.credential();
        AuthService.AuthResult result = authService.googleLogin(
                tokenVal, payload.nonce(), AuthCookieSupport.resolveClientIp(request));
        setAuthCookie(request, response, result.token());
        return authPayload(result);
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest request) {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.AUTH_COOKIE);
        AuthService.AuthResult result = authService.getCurrentAccount(token);
        return ApiResponses.ok(
                "accountType", result.accountType(),
                "profileCompleted", result.profileCompleted(),
                "account", result.account());
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(HttpServletRequest request, HttpServletResponse response) {
        String currentToken = AuthCookieSupport.resolveToken(request, AuthCookieSupport.AUTH_COOKIE);
        AuthService.AuthResult refreshed = authService.refresh(currentToken);
        setAuthCookie(request, response, refreshed.token());
        return ApiResponses.ok(
                "token", refreshed.token(),
                "accountType", refreshed.accountType(),
                "profileCompleted", refreshed.profileCompleted(),
                "account", refreshed.account());
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.AUTH_COOKIE);
        authService.logout(token);
        AuthCookieSupport.clearAuthCookie(
                request,
                response,
                AuthCookieSupport.AUTH_COOKIE,
                "Lax",
                appProperties.getAuth().isCookieSecure());
        return ApiResponses.ok("message", "Logged out successfully.");
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(
            @FlexiblePayload ForgotPasswordRequest payload,
            HttpServletRequest request) {
        String email = authService.sendForgotPasswordOtp(
                payload.name(), payload.email(), AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("message", "OTP sent to your email.", "email", email);
    }

    @PostMapping("/verify-otp")
    public Map<String, Object> verifyOtp(
            @FlexiblePayload VerifyOtpRequest payload,
            HttpServletRequest request) {
        String resetToken = authService.verifyForgotOtp(
                payload.email(), payload.otp(), AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("resetToken", resetToken, "reset_token", resetToken);
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@FlexiblePayload ResetPasswordRequest payload) {
        String tokenVal = (payload.resetToken() != null && !payload.resetToken().isBlank())
                ? payload.resetToken()
                : payload.token();
        authService.resetPassword(payload.email(), tokenVal, payload.newPassword(), payload.confirmPassword());
        return ApiResponses.ok("message", "Password reset successfully.");
    }

    private void setAuthCookie(HttpServletRequest request, HttpServletResponse response, String token) {
        AuthCookieSupport.addAuthCookie(
                request,
                response,
                AuthCookieSupport.AUTH_COOKIE,
                token,
                appProperties.getAuth().getSessionTtl(),
                "Lax",
                appProperties.getAuth().isCookieSecure());
    }

    private Map<String, Object> authPayload(AuthService.AuthResult result) {
        return ApiResponses.ok(
                "token", result.token(),
                "access_token", result.token(),
                "accountType", result.accountType(),
                "profileCompleted", result.profileCompleted(),
                "account", result.account());
    }

    public record LoginRequest(String email, String name, String password) {
    }

    public record RegisterOtpRequest(String name, String email, String accountType) {
    }

    public record RegisterRequest(
            String name,
            String email,
            String password,
            String confirmPassword,
            String otp,
            String accountType,
            String identityCard,
            String address) {
    }

    public record GoogleLoginRequest(String idToken, String credential, String nonce) {
    }

    public record ForgotPasswordRequest(String name, String email) {
    }

    public record VerifyOtpRequest(String email, String otp) {
    }

    public record ResetPasswordRequest(
            String email,
            String resetToken,
            String token,
            String newPassword,
            String confirmPassword) {
    }
}
