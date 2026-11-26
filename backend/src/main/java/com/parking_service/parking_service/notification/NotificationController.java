package com.parking_service.parking_service.notification;

import com.parking_service.parking_service.common.security.CustomerPrincipal;
import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer and staff notification endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/customer/notifications")
    public Map<String, Object> listCustomerNotifications(
            @AuthenticationPrincipal CustomerPrincipal principal,
            @RequestParam(name = "limit", required = false) String limitRaw) {
        return notificationService.listNotifications("CUSTOMER", principal.customerId(), parseLimit(limitRaw));
    }

    @PostMapping("/customer/notifications/read-all")
    public Map<String, Object> markAllCustomerRead(@AuthenticationPrincipal CustomerPrincipal principal) {
        notificationService.markAllAsRead("CUSTOMER", principal.customerId());
        return ApiResponses.ok("message", "All marked as read");
    }

    @PostMapping("/customer/notifications/{id}/read")
    public Map<String, Object> markOneCustomerRead(@PathVariable("id") String idRaw) {
        int id = parseNotificationId(idRaw);
        boolean ok = notificationService.markOneAsRead(id);
        return ApiResponses.envelope(ok);
    }

    @GetMapping("/me/notifications")
    public Map<String, Object> listStaffNotifications(
            @AuthenticationPrincipal StaffPrincipal principal,
            @RequestParam(name = "limit", required = false) String limitRaw) {
        String role = normalizeStaffRole(principal.role());
        return notificationService.listNotifications(role, null, parseLimit(limitRaw));
    }

    @PostMapping("/me/notifications/read-all")
    public Map<String, Object> markAllStaffRead(@AuthenticationPrincipal StaffPrincipal principal) {
        notificationService.markAllAsRead(normalizeStaffRole(principal.role()), null);
        return ApiResponses.ok("message", "All marked as read");
    }

    @PostMapping("/me/notifications/{id}/read")
    public Map<String, Object> markOneStaffRead(@PathVariable("id") String idRaw) {
        int id = parseNotificationId(idRaw);
        boolean ok = notificationService.markOneAsRead(id);
        return ApiResponses.envelope(ok);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @PostMapping("/notifications")
    public ResponseEntity<Map<String, Object>> createAnnouncement(
            @FlexiblePayload AnnouncementRequest payload) {
        Integer id = notificationService.createAnnouncement(
                payload.title(),
                payload.body(),
                payload.targetRole(),
                payload.eventType());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponses.ok("notificationId", id));
    }

    private String normalizeStaffRole(String role) {
        return (role != null && !role.trim().isEmpty())
                ? role.trim().toUpperCase(Locale.ROOT)
                : "STAFF";
    }

    private int parseLimit(String limitParam) {
        if (limitParam == null || limitParam.trim().isEmpty()) {
            return 50;
        }
        try {
            return Math.min(100, Math.max(1, Integer.parseInt(limitParam.trim())));
        } catch (NumberFormatException ex) {
            return 50;
        }
    }

    private int parseNotificationId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid notification ID");
        }
    }

    public record AnnouncementRequest(String title, String body, String targetRole, String eventType) {
    }
}
