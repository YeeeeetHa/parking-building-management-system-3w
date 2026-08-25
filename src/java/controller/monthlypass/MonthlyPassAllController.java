package controller.monthlypass;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.MonthlyPassJpaController;
import dto.MonthlyPass;

/**
 * Lists issued monthly passes for parking managers, with server-side paging and filters.
 */
@WebServlet(name = "MonthlyPassAllController", urlPatterns = { "/api/v1/monthly-pass/all" })
public class MonthlyPassAllController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MonthlyPassSupport.prepareJson(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        if (!"manager".equals(MonthlyPassSupport.getStaffRole(request))) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Manager access required.");
            return;
        }

        try {
            int pageSize = parsePositiveInt(request.getParameter("pageSize"), 10, 50);
            int page = parsePositiveInt(request.getParameter("page"), 1, Integer.MAX_VALUE);

            MonthlyPassJpaController.DirectoryFilter filter = new MonthlyPassJpaController.DirectoryFilter();
            String q = trim(request.getParameter("q"));
            if (!q.isEmpty()) {
                filter.queryText = q;
            }
            String status = trim(request.getParameter("status"));
            if (!status.isEmpty() && !"all".equalsIgnoreCase(status)) {
                filter.status = status;
            }
            String vehicleType = trim(request.getParameter("vehicleType"));
            if (!vehicleType.isEmpty() && !"all".equalsIgnoreCase(vehicleType)) {
                filter.vehicleTypeName = vehicleType;
            }
            String paymentMethod = trim(request.getParameter("paymentMethod"));
            if (!paymentMethod.isEmpty() && !"all".equalsIgnoreCase(paymentMethod)) {
                filter.paymentMethodName = paymentMethod;
            }
            filter.startDate = parseDateParam(request.getParameter("startDate"), false);
            filter.endExclusive = parseDateParam(request.getParameter("endDate"), true);
            filter.minPrice = parseDecimal(request.getParameter("minPrice"));
            filter.maxPrice = parseDecimal(request.getParameter("maxPrice"));

            MonthlyPassJpaController passDao = MonthlyPassSupport.passDao();
            int total = passDao.countDirectory(filter);
            int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
            if (totalPages > 0 && page > totalPages) {
                page = totalPages;
            } else if (total == 0) {
                page = 1;
            }

            int firstResult = (page - 1) * pageSize;
            List<MonthlyPass> list = total == 0
                    ? new ArrayList<MonthlyPass>()
                    : passDao.findDirectoryPage(filter, firstResult, pageSize);

            MonthlyPassJpaController.DirectoryStats stats = passDao.loadDirectoryStats();
            String revenue = stats.revenue == null ? "0" : stats.revenue.toPlainString();

            StringBuilder json = new StringBuilder("{\"success\":true,\"passes\":")
                    .append(MonthlyPassSupport.passesToJson(list))
                    .append(",\"page\":").append(page)
                    .append(",\"pageSize\":").append(pageSize)
                    .append(",\"total\":").append(total)
                    .append(",\"totalPages\":").append(totalPages)
                    .append(",\"stats\":{")
                    .append("\"active\":").append(stats.active).append(",")
                    .append("\"revenue\":").append(revenue).append(",")
                    .append("\"total\":").append(stats.total)
                    .append("}}");
            response.getWriter().write(json.toString());
        } catch (Exception ex) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to fetch monthly pass directory: " + ex.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) return defaultValue;
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) return defaultValue;
            return Math.min(value, max);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private Date parseDateParam(String raw, boolean endExclusive) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
            fmt.setLenient(false);
            Date parsed = fmt.parse(raw.trim());
            if (!endExclusive) return parsed;
            Calendar cal = Calendar.getInstance();
            cal.setTime(parsed);
            cal.add(Calendar.DATE, 1);
            return cal.getTime();
        } catch (ParseException ignored) {
            return null;
        }
    }

    private BigDecimal parseDecimal(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
