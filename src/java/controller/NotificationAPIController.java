package controller;

import dao.StaffJpaController;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import dao.SystemNotificationJpaController;
import dto.SystemNotification;
import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Provides REST endpoints for system notifications, authenticated strictly via
 * {@code SP_CUST_AUTH} (customer portal) or {@code SP_AUTH} (staff/admin portal).
 *
 * <ul>
 *   <li>{@code GET  /api/v1/customer/notifications} — customer's notifications</li>
 *   <li>{@code POST /api/v1/customer/notifications/read-all} — mark customer notifications read</li>
 *   <li>{@code POST /api/v1/customer/notifications/{id}/read} — mark single notification read</li>
 *   <li>{@code GET  /api/v1/me/notifications} — staff member's role notifications</li>
 *   <li>{@code POST /api/v1/me/notifications/read-all} — mark staff role notifications read</li>
 *   <li>{@code POST /api/v1/me/notifications/{id}/read} — mark single notification read</li>
 *   <li>{@code POST /api/v1/notifications} — publish announcement (admin, manager, staff)</li>
 * </ul>
 */
@WebServlet(name = "NotificationAPIController", urlPatterns = {
        "/api/v1/customer/notifications",
        "/api/v1/customer/notifications/*",
        "/api/v1/me/notifications",
        "/api/v1/me/notifications/*",
        "/api/v1/notifications" })
public class NotificationAPIController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final SystemNotificationJpaController notificationDao = JpaFactory.get(SystemNotificationJpaController.class);
    private final SessionManager sessionManager = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String path = apiPath(request);
        String role;
        Integer customerId = null;

        if ("/api/v1/customer/notifications".equals(path)) {
            customerId = resolveCustomerId(request);
            if (customerId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                return;
            }
            role = "CUSTOMER";
        } else if ("/api/v1/me/notifications".equals(path)) {
            String token = AuthUtils.requireAuthenticated(request, response, sessionManager);
            if (token == null) return;
            String staffRole = sessionManager.getRoleByToken(token);
            role = staffRole != null && !staffRole.trim().isEmpty()
                    ? staffRole.trim().toUpperCase(Locale.ROOT) : "STAFF";
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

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
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String servletPath = request.getServletPath();
        String path = apiPath(request);

        if ("/api/v1/notifications".equals(path)) {
            handleCreateAnnouncement(request, response);
            return;
        }

        if ("/api/v1/customer/notifications".equals(servletPath)) {
            Integer customerId = resolveCustomerId(request);
            if (customerId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                return;
            }
            handleMarkAction(request, response, "CUSTOMER", customerId);
            return;
        }

        if ("/api/v1/me/notifications".equals(servletPath)) {
            String token = AuthUtils.requireAuthenticated(request, response, sessionManager);
            if (token == null) return;
            String staffRole = sessionManager.getRoleByToken(token);
            String role = staffRole != null && !staffRole.trim().isEmpty()
                    ? staffRole.trim().toUpperCase(Locale.ROOT) : "STAFF";
            handleMarkAction(request, response, role, null);
            return;
        }

        JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
    }

    private void handleMarkAction(HttpServletRequest request, HttpServletResponse response,
            String role, Integer customerId) throws IOException {
        String[] segs = pathSegments(request);
        if (segs.length == 1 && "read-all".equals(segs[0])) {
            notificationDao.markAllAsRead(role, customerId);
            JsonResponse.ok(response, "message", "All marked as read");
            return;
        }
        if (segs.length == 2 && "read".equals(segs[1])) {
            Integer id = parsePositiveInt(segs[0]);
            if (id == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid notification ID");
                return;
            }
            boolean ok = notificationDao.markAsRead(id);
            JsonResponse.status(response, HttpServletResponse.SC_OK, ok);
            return;
        }
        JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Invalid notification action");
    }

    private void handleCreateAnnouncement(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (AuthUtils.requireRole(request, response, sessionManager, "admin", "manager", "staff") == null) {
            return;
        }
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String title = extractParam(request, json, form, "title");
        String body = extractParam(request, json, form, "body");
        String targetRole = extractParam(request, json, form, "targetRole");
        String eventType = extractParam(request, json, form, "eventType");

        if (title == null || title.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Notification title is required.");
            return;
        }

        SystemNotification notif = new SystemNotification();
        notif.setTitle(title.trim());
        notif.setBody(body != null ? body.trim() : "");
        notif.setTargetRole(targetRole != null && !targetRole.trim().isEmpty() ? targetRole.trim() : "ALL");
        notif.setEventType(eventType != null && !eventType.trim().isEmpty() ? eventType.trim() : "CUSTOM_ANNOUNCEMENT");
        notif.setCreatedAt(new Date());
        notif.setIsRead(false);
        notificationDao.create(notif);

        JsonResponse.created(response, "notificationId", notif.getNotificationId());
    }
}
