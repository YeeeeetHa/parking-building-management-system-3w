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

import dao.RevenueadjustmentJpaController;
import dto.Revenueadjustment;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Handles revenue adjustment log listing for administrators.
 * Endpoint: GET /api/v1/admin/revenue-adjustments
 */
@WebServlet(name = "RevenueAdjustmentLogController", urlPatterns = { "/api/v1/admin/revenue-adjustments" })
public class RevenueAdjustmentLogController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final RevenueadjustmentJpaController revenueDao = JpaFactory.getRevenueadjustmentController();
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
            List<Revenueadjustment> adjustments = revenueDao.findRevenueadjustmentEntities();
            
            // Sort by createdAt desc, then adjustmentId desc
            Collections.sort(adjustments, new Comparator<Revenueadjustment>() {
                @Override
                public int compare(Revenueadjustment o1, Revenueadjustment o2) {
                    if (o1.getCreatedAt() != null && o2.getCreatedAt() != null) {
                        int comp = o2.getCreatedAt().compareTo(o1.getCreatedAt());
                        if (comp != 0) {
                            return comp;
                        }
                    }
                    return Long.compare(o2.getAdjustmentId(), o1.getAdjustmentId());
                }
            });

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Revenueadjustment adj : adjustments) {
                if (!first) {
                    json.append(',');
                }
                first = false;

                json.append("{\"adjustmentId\":").append(adj.getAdjustmentId())
                    .append(",\"exceptionId\":").append(adj.getExceptionId())
                    .append(",\"bookingId\":").append(adj.getBookingId() != null ? adj.getBookingId() : "null")
                    .append(",\"paymentId\":").append(adj.getPaymentId() != null ? adj.getPaymentId() : "null")
                    .append(",\"adjustmentType\":\"").append(esc(adj.getAdjustmentType())).append('"')
                    .append(",\"amount\":").append(adj.getAmount() != null ? adj.getAmount().doubleValue() : 0.0)
                    .append(",\"status\":\"").append(esc(adj.getStatus())).append('"')
                    .append(",\"reference\":\"").append(esc(adj.getReference())).append('"')
                    .append(",\"createdAt\":\"").append(adj.getCreatedAt() != null ? sdf.format(adj.getCreatedAt()) : "").append('"')
                    .append(",\"updatedAt\":\"").append(adj.getUpdatedAt() != null ? sdf.format(adj.getUpdatedAt()) : "").append('"')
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
