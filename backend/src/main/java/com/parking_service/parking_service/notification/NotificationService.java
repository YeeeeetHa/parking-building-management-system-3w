package com.parking_service.parking_service.notification;

import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.notification.NotificationMapper.NotificationItemDto;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notification listing, read-state updates, and staff announcement publishing.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final SystemNotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    @Transactional(readOnly = true)
    public Map<String, Object> listNotifications(String role, Integer customerId, int limit) {
        List<SystemNotification> list = fetchForUser(role, customerId, limit);
        long unreadCount = list.stream().filter(n -> !Boolean.TRUE.equals(n.getIsRead())).count();
        List<NotificationItemDto> data = list.stream().map(notificationMapper::toItemDto).toList();
        return ApiResponses.ok("unreadCount", unreadCount, "data", data);
    }

    @Transactional
    public void markAllAsRead(String role, Integer customerId) {
        List<SystemNotification> list = fetchForUser(role, customerId, 100);
        for (SystemNotification notif : list) {
            if ("USER".equalsIgnoreCase(notif.getTargetRole()) && !Boolean.TRUE.equals(notif.getIsRead())) {
                notif.setIsRead(Boolean.TRUE);
                notificationRepository.save(notif);
            }
        }
    }

    @Transactional
    public boolean markOneAsRead(Integer notificationId) {
        SystemNotification notif = notificationRepository.findById(notificationId).orElse(null);
        if (notif == null) {
            return false;
        }
        if ("USER".equalsIgnoreCase(notif.getTargetRole())) {
            notif.setIsRead(Boolean.TRUE);
            notificationRepository.save(notif);
        }
        return true;
    }

    @Transactional
    public Integer createAnnouncement(String title, String body, String targetRole, String eventType) {
        if (title == null || title.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Notification title is required.");
        }
        String role = targetRole == null || targetRole.trim().isEmpty()
                ? "ALL"
                : targetRole.trim().toUpperCase(Locale.ROOT);
        if ("STAFF_ALL".equals(role)) {
            role = "STAFF";
        } else if (!"ALL".equals(role) && !"STAFF".equals(role)
                && !"MANAGER".equals(role) && !"ADMIN".equals(role)) {
            role = "ALL";
        }
        String resolvedEventType = eventType == null || eventType.trim().isEmpty()
                ? "CUSTOM_ANNOUNCEMENT"
                : eventType.trim();

        SystemNotification notif = SystemNotification.builder()
                .title(title.trim())
                .body(body != null ? body.trim() : "")
                .targetRole(role)
                .eventType(resolvedEventType)
                .isRead(Boolean.FALSE)
                .createdAt(LocalDateTime.now())
                .build();
        return notificationRepository.save(notif).getNotificationId();
    }

    private List<SystemNotification> fetchForUser(String role, Integer customerId, int limit) {
        String roleUpper = role == null ? "CUSTOMER" : role.trim().toUpperCase(Locale.ROOT);
        PageRequest page = PageRequest.of(0, limit > 0 ? limit : 50);
        if ("CUSTOMER".equals(roleUpper) || "USER".equals(roleUpper)) {
            return customerId != null
                    ? notificationRepository.findForCustomer(customerId, page)
                    : notificationRepository.findBroadcastAll(page);
        }
        if ("ADMIN".equals(roleUpper)) {
            return notificationRepository.findForAdmin(page);
        }
        return notificationRepository.findForStaff(page);
    }
}
