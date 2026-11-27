package com.parking_service.parking_service.account;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Signed-in account self-service profile, avatar upload, and password endpoints ({@code /api/v1/me/**}).
 */
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class AccountSelfController {

    private final AccountService accountService;

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @GetMapping("/profile")
    public Map<String, Object> getProfile(@AuthenticationPrincipal AccountPrincipal principal) {
        return accountService.getOwnProfile(principal.accountId());
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload ProfileUpdateRequest payload) {
        AccountMapper.AccountSummaryDto updated = accountService.updateOwnProfile(
                principal.accountId(), payload.email(), payload.phone());
        return ApiResponses.ok("message", "Account information updated successfully.", "account", updated);
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @PostMapping("/profile/picture")
    public Map<String, Object> uploadProfilePicture(
            @AuthenticationPrincipal AccountPrincipal principal,
            @RequestPart("file") MultipartFile file) {
        String profilePicture = accountService.uploadProfilePicture(principal.accountId(), file);
        return ApiResponses.ok("profilePicture", profilePicture);
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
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

    public record ProfileUpdateRequest(String email, String phone) {
    }

    public record PasswordChangeRequest(String oldPassword, String newPassword, String confirmPassword) {
    }
}
