package com.parking_service.parking_service.notification;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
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
 * Unified notification endpoints across {@code CUSTOMER}, {@code PARKING_OWNER}, and {@code ADMIN}.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @GetMapping({"/me/notifications", "/customer/notifications"})
    public Map<String, Object> listMyNotifications(
            @AuthenticationPrincipal AccountPrincipal principal,
            @RequestParam(name = "limit", required = false) String limitRaw) {
        return notificationService.listNotifications(
                principal.accountType(), principal.accountId(), parseLimit(limitRaw));
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @PostMapping({"/me/notifications/read-all", "/customer/notifications/read-all"})
    public Map<String, Object> markAllRead(@AuthenticationPrincipal AccountPrincipal principal) {
        notificationService.markAllAsRead(principal.accountType(), principal.accountId());
        return ApiResponses.ok("message", "All marked as read");
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @PostMapping({"/me/notifications/{id}/read", "/customer/notifications/{id}/read"})
    public Map<String, Object> markOneRead(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("id") String idRaw) {
        int id = parseNotificationId(idRaw);
        boolean ok = notificationService.markOneAsRead(id, principal.accountId());
        return ApiResponses.envelope(ok);
    }

    @PreAuthorize("hasRole('ADMIN')")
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
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_ID", "Invalid notification ID");
        }
    }

    public record AnnouncementRequest(String title, String body, String targetRole, String eventType) {
    }
}
