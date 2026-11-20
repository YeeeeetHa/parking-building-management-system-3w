package controller;

import dao.SystemNotificationJpaController;
import dto.Customer;
import dto.Staff;
import dto.SystemNotification;
import utils.JpaFactory;
import utils.JsonResponse;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * Controller providing REST API endpoints for global system notifications.
 * Supports retrieval, real-time unread counts, and read status management for
 * administrative staff, parking attendants, and logged-in customers.
 */
@WebServlet(name = "NotificationAPIController", urlPatterns = {"/api/v1/notifications", "/api/v1/notifications/*"})
public class NotificationAPIController extends HttpServlet {

    private final SystemNotificationJpaController notificationDao = JpaFactory.getSystemNotificationController();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Credentials", "true");

        String role = resolveRole(request);
        Integer customerId = resolveCustomerId(request);

        int limit = 50;
        String limitParam = request.getParameter("limit");
        if (limitParam != null && !limitParam.trim().isEmpty()) {
            try {
                limit = Math.min(100, Math.max(1, Integer.parseInt(limitParam.trim())));
            } catch (NumberFormatException ignored) {}
        }

        List<SystemNotification> list = notificationDao.findNotificationsForUser(role, customerId, limit);

        SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        isoFmt.setTimeZone(TimeZone.getTimeZone("UTC"));

        long unreadCount = list.stream().filter(n -> !Boolean.TRUE.equals(n.getIsRead())).count();
        List<Object> data = JsonResponse.mapList(list, n -> JsonResponse.obj(
                "notificationId", n.getNotificationId(),
                "eventType", JsonResponse.str(n.getEventType()),
                "title", JsonResponse.str(n.getTitle()),
                "body", JsonResponse.str(n.getBody()),
                "targetRole", JsonResponse.str(n.getTargetRole()),
                "entityType", n.getEntityType(),
                "entityId", n.getEntityId(),
                "createdAt", n.getCreatedAt() != null ? isoFmt.format(n.getCreatedAt()) : "",
                "isRead", Boolean.valueOf(Boolean.TRUE.equals(n.getIsRead()))));

        JsonResponse.ok(response, "unreadCount", Long.valueOf(unreadCount), "data", data);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Credentials", "true");

        String action = request.getParameter("action");
        if ("mark-read".equalsIgnoreCase(action)) {
            String idStr = request.getParameter("id");
            if (idStr != null && !idStr.trim().isEmpty()) {
                try {
                    int id = Integer.parseInt(idStr.trim());
                    boolean ok = notificationDao.markAsRead(id);
                    JsonResponse.status(response, HttpServletResponse.SC_OK, ok);
                    return;
                } catch (NumberFormatException ignored) {}
            }
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid notification ID");
            return;
        }

        if ("mark-all-read".equalsIgnoreCase(action)) {
            String role = resolveRole(request);
            Integer customerId = resolveCustomerId(request);
            notificationDao.markAllAsRead(role, customerId);
            JsonResponse.ok(response, "message", "All marked as read");
            return;
        }

        // Custom notification creation (Admin / Staff only)
        String role = resolveRole(request);
        if ("ADMIN".equalsIgnoreCase(role) || "STAFF".equalsIgnoreCase(role) || "MANAGER".equalsIgnoreCase(role)) {
            String title = request.getParameter("title");
            String body = request.getParameter("body");
            String targetRole = request.getParameter("targetRole");
            String eventType = request.getParameter("eventType");

            if (title != null && !title.trim().isEmpty()) {
                SystemNotification notif = new SystemNotification();
                notif.setTitle(title.trim());
                notif.setBody(body != null ? body.trim() : "");
                notif.setTargetRole(targetRole != null && !targetRole.trim().isEmpty() ? targetRole.trim() : "ALL");
                notif.setEventType(eventType != null && !eventType.trim().isEmpty() ? eventType.trim() : "CUSTOM_ANNOUNCEMENT");
                notif.setCreatedAt(new Date());
                notif.setIsRead(false);
                notificationDao.create(notif);

                JsonResponse.created(response, "notificationId", notif.getNotificationId());
                return;
            }
        }

        JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid request action");
    }

    private String resolveRole(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object staffObj = session.getAttribute("staff");
            if (staffObj instanceof Staff) {
                Staff s = (Staff) staffObj;
                return s.getRole() != null ? s.getRole().trim().toUpperCase() : "STAFF";
            }
            Object custObj = session.getAttribute("customer");
            if (custObj instanceof Customer) {
                return "CUSTOMER";
            }
        }
        // Fallback header for API clients
        String roleHeader = request.getHeader("X-User-Role");
        if (roleHeader != null && !roleHeader.trim().isEmpty()) {
            return roleHeader.trim().toUpperCase();
        }
        return "CUSTOMER";
    }

    private Integer resolveCustomerId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object custObj = session.getAttribute("customer");
            if (custObj instanceof Customer) {
                return ((Customer) custObj).getCustomerId();
            }
        }
        String custIdHeader = request.getHeader("X-Customer-Id");
        if (custIdHeader != null && !custIdHeader.trim().isEmpty()) {
            try {
                return Integer.parseInt(custIdHeader.trim());
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }
}
