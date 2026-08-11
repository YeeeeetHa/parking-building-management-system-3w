package controller;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Comparator;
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
            List<Auditlog> logs = auditDao.findAuditlogEntities();
            
            // Sort by createdAt desc, then auditId desc
            Collections.sort(logs, new Comparator<Auditlog>() {
                @Override
                public int compare(Auditlog o1, Auditlog o2) {
                    if (o1.getCreatedAt() != null && o2.getCreatedAt() != null) {
                        int comp = o2.getCreatedAt().compareTo(o1.getCreatedAt());
                        if (comp != 0) {
                            return comp;
                        }
                    }
                    return Integer.compare(o2.getAuditId(), o1.getAuditId());
                }
            });

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            StringBuilder json = new StringBuilder("[");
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
            json.append(']');

            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print(json.toString());
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\"Server error.\"}");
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
