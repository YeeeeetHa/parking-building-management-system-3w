package com.parking_service.parking_service.customer;

import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.security.CustomerPrincipal;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated customer portal profile and password endpoints ({@code /api/v1/customer/*}).
 */
@RestController
@RequestMapping("/api/v1/customer")
@RequiredArgsConstructor
public class CustomerPortalController {

    private final CustomerService customerService;

    @GetMapping("/profile")
    public Map<String, Object> getProfile(@AuthenticationPrincipal CustomerPrincipal principal) {
        return ApiResponses.ok("customer", customerService.getActivePortalProfile(principal.customerId()));
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @AuthenticationPrincipal CustomerPrincipal principal,
            @FlexiblePayload ProfileUpdateRequest payload) {
        CustomerMapper.CustomerProfileDto updated = customerService.updatePortalProfile(
                principal.customerId(),
                payload.name(),
                payload.email(),
                payload.identityCard(),
                payload.address(),
                payload.otp());
        return ApiResponses.ok("message", "Profile updated successfully.", "customer", updated);
    }

    @PostMapping("/profile/email-otp")
    public Map<String, Object> sendEmailOtp(
            @AuthenticationPrincipal CustomerPrincipal principal,
            @FlexiblePayload EmailOtpRequest payload,
            HttpServletRequest request) {
        String email = customerService.sendChangeEmailOtp(
                principal.customerId(),
                payload.email(),
                AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("message", "Verification code sent to your new email.", "email", email);
    }

    @PutMapping("/password")
    public Map<String, Object> changePassword(
            @AuthenticationPrincipal CustomerPrincipal principal,
            @FlexiblePayload PasswordChangeRequest payload) {
        customerService.changePortalPassword(
                principal.customerId(),
                payload.oldPassword(),
                payload.newPassword(),
                payload.confirmPassword());
        return ApiResponses.ok("message", "Password changed successfully.");
    }

    public record ProfileUpdateRequest(
            String name,
            String email,
            String identityCard,
            String address,
            String otp) {
    }

    public record EmailOtpRequest(String email) {
    }

    public record PasswordChangeRequest(
            String oldPassword,
            String newPassword,
            String confirmPassword) {
    }
}
