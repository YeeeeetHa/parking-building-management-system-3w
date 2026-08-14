package controller;

import dao.SystemNotificationJpaController;
import dto.Customer;
import dto.Staff;
import dto.SystemNotification;
import utils.JpaFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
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
        response.setContentType("application/json;charset=UTF-8");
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

        PrintWriter out = response.getWriter();
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"success\":true,");
        
        long unreadCount = list.stream().filter(n -> !Boolean.TRUE.equals(n.getIsRead())).count();
        sb.append("\"unreadCount\":").append(unreadCount).append(',');
        sb.append("\"data\":[");

        boolean first = true;
        for (SystemNotification n : list) {
            if (!first) sb.append(',');
            first = false;
            sb.append('{')
              .append("\"notificationId\":").append(n.getNotificationId()).append(',')
              .append("\"eventType\":\"").append(escapeJson(n.getEventType())).append("\",")
              .append("\"title\":\"").append(escapeJson(n.getTitle())).append("\",")
              .append("\"body\":\"").append(escapeJson(n.getBody() != null ? n.getBody() : "")).append("\",")
              .append("\"targetRole\":\"").append(escapeJson(n.getTargetRole())).append("\",")
              .append("\"entityType\":").append(n.getEntityType() != null ? "\"" + escapeJson(n.getEntityType()) + "\"" : "null").append(',')
              .append("\"entityId\":").append(n.getEntityId() != null ? n.getEntityId() : "null").append(',')
              .append("\"createdAt\":\"").append(n.getCreatedAt() != null ? isoFmt.format(n.getCreatedAt()) : "").append("\",")
              .append("\"isRead\":").append(Boolean.TRUE.equals(n.getIsRead()))
              .append('}');
        }
        sb.append("]}");
        out.write(sb.toString());
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Credentials", "true");

        String action = request.getParameter("action");
        if ("mark-read".equalsIgnoreCase(action)) {
            String idStr = request.getParameter("id");
            if (idStr != null && !idStr.trim().isEmpty()) {
                try {
                    int id = Integer.parseInt(idStr.trim());
                    boolean ok = notificationDao.markAsRead(id);
                    response.getWriter().write("{\"success\":" + ok + "}");
                    return;
                } catch (NumberFormatException ignored) {}
            }
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Invalid notification ID\"}");
            return;
        }

        if ("mark-all-read".equalsIgnoreCase(action)) {
            String role = resolveRole(request);
            Integer customerId = resolveCustomerId(request);
            notificationDao.markAllAsRead(role, customerId);
            response.getWriter().write("{\"success\":true,\"message\":\"All marked as read\"}");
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

                response.setStatus(HttpServletResponse.SC_CREATED);
                response.getWriter().write("{\"success\":true,\"notificationId\":" + notif.getNotificationId() + "}");
                return;
            }
        }

        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.getWriter().write("{\"success\":false,\"message\":\"Invalid request action\"}");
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

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\b", "\\b")
                .replace("\f", "\\f")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
