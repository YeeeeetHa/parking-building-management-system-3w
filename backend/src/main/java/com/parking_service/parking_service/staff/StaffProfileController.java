package com.parking_service.parking_service.staff;

import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Signed-in staff self-service profile and password endpoints under {@code /api/v1/me/*}.
 */
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class StaffProfileController {

    private final StaffService staffService;

    @GetMapping("/profile")
    public Map<String, Object> getProfile(@AuthenticationPrincipal StaffPrincipal principal) {
        return staffService.getOwnProfile(principal.staffId());
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload ProfileUpdateRequest payload) {
        staffService.updateOwnProfile(principal.staffId(), payload.email(), payload.phone());
        return ApiResponses.ok("message", "Account information updated successfully.");
    }

    @PutMapping("/password")
    public Map<String, Object> changePassword(
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload PasswordChangeRequest payload) {
        staffService.changeOwnPassword(
                principal.staffId(),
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
