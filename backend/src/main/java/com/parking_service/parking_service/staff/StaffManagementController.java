package com.parking_service.parking_service.staff;

import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative staff directory and lifecycle endpoints ({@code /api/v1/staff}).
 */
@RestController
@RequestMapping("/api/v1/staff")
@RequiredArgsConstructor
public class StaffManagementController {

    private final StaffService staffService;

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public Map<String, Object> listStaff() {
        return staffService.listStaffDirectory();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<Map<String, Object>> addStaff(
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload CreateStaffRequest payload) {
        staffService.addStaff(
                principal.staffId(),
                payload.name(),
                payload.phone(),
                payload.email(),
                payload.role(),
                payload.password());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok("message", "Staff added successfully."));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public Map<String, Object> updateStaff(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload UpdateStaffRequest payload) {
        int staffId = parseStaffId(idRaw);
        staffService.updateStaff(
                principal.staffId(),
                staffId,
                payload.name(),
                payload.phone(),
                payload.email(),
                payload.role());
        return ApiResponses.ok("message", "Staff profile updated successfully.");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public Map<String, Object> removeStaff(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload ReasonRequest payload) {
        int staffId = parseStaffId(idRaw);
        staffService.removeStaff(principal.staffId(), staffId, payload.reason());
        return ApiResponses.ok("message", "Staff account removed and deactivation email sent.");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/lock")
    public Map<String, Object> lockOrUnlockStaff(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload LockRequest payload) {
        int staffId = parseStaffId(idRaw);
        return staffService.lockOrUnlockStaff(principal.staffId(), staffId, payload.action(), payload.reason());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/role")
    public Map<String, Object> changeRole(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload RoleRequest payload) {
        int staffId = parseStaffId(idRaw);
        String role = staffService.changeRole(principal.staffId(), staffId, payload.role());
        return ApiResponses.ok("role", role);
    }

    private int parseStaffId(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid staff_id.");
        }
    }

    public record CreateStaffRequest(String name, String phone, String email, String role, String password) {
    }

    public record UpdateStaffRequest(String name, String phone, String email, String role) {
    }

    public record LockRequest(String action, String reason) {
    }

    public record RoleRequest(String role) {
    }

    public record ReasonRequest(String reason) {
    }
}
