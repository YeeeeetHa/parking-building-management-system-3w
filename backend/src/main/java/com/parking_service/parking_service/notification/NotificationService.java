package com.parking_service.parking_service.notification;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.notification.NotificationMapper.NotificationItemDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notification listing, read-state updates, targeted alerts, and admin announcement publishing.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Set<String> BROADCAST_ROLES = Set.of("ALL", "CUSTOMER", "PARKING_OWNER", "ADMIN");

    private final SystemNotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public Map<String, Object> listNotifications(String accountType, Integer accountId, int limit) {
        List<SystemNotification> list = fetchForAccount(accountType, accountId, limit);
        long unreadCount = list.stream().filter(n -> !Boolean.TRUE.equals(n.getIsRead())).count();
        List<NotificationItemDto> data = list.stream().map(notificationMapper::toItemDto).toList();
        return ApiResponses.ok("unreadCount", unreadCount, "data", data);
    }

    @Transactional
    public void markAllAsRead(String accountType, Integer accountId) {
        List<SystemNotification> list = fetchForAccount(accountType, accountId, 100);
        for (SystemNotification notif : list) {
            if ("USER".equalsIgnoreCase(notif.getTargetRole()) && !Boolean.TRUE.equals(notif.getIsRead())) {
                notif.setIsRead(Boolean.TRUE);
                notificationRepository.save(notif);
            }
        }
    }

    @Transactional
    public boolean markOneAsRead(Integer notificationId, Integer callerAccountId) {
        SystemNotification notif = notificationRepository.findById(notificationId).orElse(null);
        if (notif == null) {
            return false;
        }
        if ("USER".equalsIgnoreCase(notif.getTargetRole())
                && notif.getAccount() != null
                && notif.getAccount().getAccountId().equals(callerAccountId)) {
            notif.setIsRead(Boolean.TRUE);
            notificationRepository.save(notif);
        }
        return true;
    }

    @Transactional
    public Integer createAnnouncement(String title, String body, String targetRole, String eventType) {
        if (title == null || title.trim().isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Notification title is required.");
        }
        String role = targetRole == null || targetRole.trim().isEmpty()
                ? "ALL"
                : targetRole.trim().toUpperCase(Locale.ROOT);
        if (!BROADCAST_ROLES.contains(role)) {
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

    @Transactional
    public void notifyAccount(
            Integer accountId,
            String eventType,
            String title,
            String body,
            String entityType,
            Integer entityId) {
        if (accountId == null) {
            return;
        }
        Account accountRef = em.getReference(Account.class, accountId);
        SystemNotification notif = SystemNotification.builder()
                .eventType(eventType)
                .title(title)
                .body(body)
                .targetRole("USER")
                .account(accountRef)
                .entityType(entityType)
                .entityId(entityId)
                .isRead(Boolean.FALSE)
                .createdAt(LocalDateTime.now())
                .build();
        notificationRepository.save(notif);
    }

    private List<SystemNotification> fetchForAccount(String accountType, Integer accountId, int limit) {
        String normType = accountType == null ? "CUSTOMER" : accountType.trim().toUpperCase(Locale.ROOT);
        PageRequest page = PageRequest.of(0, limit > 0 ? limit : 50);
        if (accountId == null) {
            return notificationRepository.findBroadcastAll(page);
        }
        return notificationRepository.findForAccount(accountId, normType, page);
    }
}
