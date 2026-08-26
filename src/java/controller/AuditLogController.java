package controller;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dto.Auditlog;
import dto.Staff;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Handles system audit log listing for administrators.
 * Endpoint: GET /api/v1/admin/audit-logs
 */
@WebServlet(name = "AuditLogController", urlPatterns = { "/api/v1/admin/audit-logs" })
public class AuditLogController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) {
            return;
        }

        try {
            boolean paginate = request.getParameter("page") != null || request.getParameter("pageSize") != null || request.getParameter("q") != null;

            int pageSize = parsePositiveInt(request.getParameter("pageSize"), 25, 100);
            int page = parsePositiveInt(request.getParameter("page"), 1, Integer.MAX_VALUE);

            AuditlogJpaController.AuditLogFilter filter = new AuditlogJpaController.AuditLogFilter();
            filter.actorQuery = request.getParameter("actorQuery");
            if (filter.actorQuery == null) filter.actorQuery = request.getParameter("q");
            filter.action = request.getParameter("action");
            filter.targetQuery = request.getParameter("targetQuery");
            filter.detailQuery = request.getParameter("detailQuery");
            filter.startDate = parseDateParam(request.getParameter("startDate"), false);
            filter.endDateExclusive = parseDateParam(request.getParameter("endDate"), true);
            filter.sortKey = request.getParameter("sortKey");
            filter.sortDir = request.getParameter("sortDir");

            int total = auditDao.countDirectory(filter);
            int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
            if (totalPages > 0 && page > totalPages) {
                page = totalPages;
            } else if (total == 0) {
                page = 1;
            }

            int firstResult = (page - 1) * pageSize;
            List<Auditlog> logs = auditDao.findDirectoryPage(filter, firstResult, pageSize);

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            StringBuilder json = new StringBuilder();
            if (paginate) {
                json.append("{\"success\":true,\"total\":").append(total)
                    .append(",\"page\":").append(page)
                    .append(",\"pageSize\":").append(pageSize)
                    .append(",\"totalPages\":").append(totalPages)
                    .append(",\"items\":[");
            } else {
                json.append("[");
            }

            boolean first = true;
            for (Auditlog log : logs) {
                if (!first) {
                    json.append(',');
                }
                first = false;

                String staffName = "";
                String staffEmail = "";
                Staff staff = log.getStaffId();
                if (staff != null) {
                    staffName = staff.getName();
                    staffEmail = staff.getEmail();
                }

                json.append("{\"auditId\":").append(log.getAuditId())
                    .append(",\"action\":\"").append(esc(log.getAction())).append('"')
                    .append(",\"targetType\":\"").append(esc(log.getTargetType())).append('"')
                    .append(",\"targetId\":\"").append(esc(log.getTargetId())).append('"')
                    .append(",\"detail\":\"").append(esc(log.getDetail())).append('"')
                    .append(",\"createdAt\":\"").append(log.getCreatedAt() != null ? sdf.format(log.getCreatedAt()) : "").append('"')
                    .append(",\"staffName\":\"").append(esc(staffName)).append('"')
                    .append(",\"staffEmail\":\"").append(esc(staffEmail)).append('"')
                    .append('}');
            }

            if (paginate) {
                json.append("]}");
            } else {
                json.append(']');
            }

            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print(json.toString());
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\"Server error.\"}");
        }
    }

    private Date parseDateParam(String val, boolean isEndExclusive) {
        if (val == null || val.trim().isEmpty()) return null;
        try {
            SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
            Date d = df.parse(val.trim());
            if (isEndExclusive) {
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.setTime(d);
                cal.add(java.util.Calendar.DATE, 1);
                return cal.getTime();
            }
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    private int parsePositiveInt(String val, int fallback, int max) {
        if (val == null || val.trim().isEmpty()) return fallback;
        try {
            int parsed = Integer.parseInt(val.trim());
            if (parsed < 1) return fallback;
            if (max > 0 && parsed > max) return max;
            return parsed;
        } catch (Exception e) {
            return fallback;
        }
    }

    private String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
