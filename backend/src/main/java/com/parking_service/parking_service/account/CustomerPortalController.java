package com.parking_service.parking_service.account;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated customer portal profile and password endpoints ({@code /api/v1/customer/**}).
 */
@RestController
@RequestMapping("/api/v1/customer")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class CustomerPortalController {

    private final AccountService accountService;

    @GetMapping("/profile")
    public Map<String, Object> getProfile(@AuthenticationPrincipal AccountPrincipal principal) {
        AccountMapper.AccountSummaryDto profile = accountService.getCustomerProfile(principal.accountId());
        return ApiResponses.ok("account", profile, "customer", profile);
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload ProfileUpdateRequest payload) {
        AccountMapper.AccountSummaryDto updated = accountService.updateCustomerProfile(
                principal.accountId(),
                payload.name(),
                payload.email(),
                payload.phone(),
                payload.identityCard(),
                payload.address(),
                payload.otp());
        return ApiResponses.ok("message", "Profile updated successfully.", "account", updated, "customer", updated);
    }

    @PostMapping("/profile/email-otp")
    public Map<String, Object> sendEmailOtp(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload EmailOtpRequest payload,
            HttpServletRequest request) {
        String email = accountService.sendChangeEmailOtp(
                principal.accountId(),
                payload.email(),
                AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("message", "Verification code sent to your new email.", "email", email);
    }

    @PutMapping("/password")
    public Map<String, Object> changePassword(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload PasswordChangeRequest payload) {
        accountService.changeOwnPassword(
                principal.accountId(),
                payload.oldPassword(),
                payload.newPassword(),
                payload.confirmPassword());
        return ApiResponses.ok("message", "Password changed successfully.");
    }

    public record ProfileUpdateRequest(
            String name,
            String email,
            String phone,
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
