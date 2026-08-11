/*
 * StaffDashboardController
 *
 * Serves the staff dashboard JSON payload with real-time parking-lot
 * statistics: slot availability, zone breakdown, active vehicle types,
 * total revenue, and today's payment summary.
 *
 * GET /api/v1/staff/dashboard — returns the full dashboard data object.
 *
 * Required roles: admin, manager, staff, attendant, parking_staff
 */
package controller;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.BookingJpaController;
import dao.ParkingslotJpaController;
import dao.PaymentJpaController;
import dao.RevenueadjustmentJpaController;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

@WebServlet(name = "StaffDashboardController", urlPatterns = { "/api/v1/staff/dashboard" })
public class StaffDashboardController extends HttpServlet {

    // DAO fields
    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final PaymentJpaController paymentDao = JpaFactory.getPaymentController();
    private final RevenueadjustmentJpaController revenueDao = JpaFactory.getRevenueadjustmentController();

    /*
     * SessionManager uses the JPA-backed StaffJpaController for role lookups
     * while maintaining the same in-memory token registry for session management.
     */
    private final SessionManager sessionManager = new SessionManager(JpaFactory.getStaffController());

    // Authorization helpers

    /**
     * Checks that the requester holds a staff role permitted to view the
     * dashboard.
     *
     * @param request  the HTTP request containing the auth token
     * @param response the HTTP response used to send a 401/403 error
     * @return the validated token, or {@code null} when unauthorized
     * @throws IOException if writing an authorization error response fails
     */
    private String requireStaff(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionManager,
                "manager", "staff");
    }

    // HTTP method handlers

    /**
     * Handles GET requests to retrieve all dashboard statistics.
     *
     * @param request  the HTTP request
     * @param response the HTTP response used to write the JSON payload
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        String token = requireStaff(request, response);
        if (token == null) {
            return;
        }

        try (PrintWriter out = response.getWriter()) {

            // --- Slot totals ---
            int[] totals = slotDao.getSlotSummaryTotals();
            int totalSlots = totals[0];
            int occupied = totals[1];
            int reserved = totals[2];
            int available = Math.max(0, totalSlots - occupied - reserved);

            // --- Zone breakdown ---
            List<Object[]> zoneRows = slotDao.getSlotZoneBreakdown();
            StringBuilder zonesJson = new StringBuilder("[");
            boolean first = true;
            for (Object[] row : zoneRows) {
                if (!first) zonesJson.append(",");
                first = false;
                String areaCode = (String) row[0];
                int zoneTotal    = ((Number) row[1]).intValue();
                int zoneOccupied = ((Number) row[2]).intValue();
                zonesJson.append("{")
                    .append("\"area_code\":\"").append(areaCode).append("\",")
                    .append("\"total\":").append(zoneTotal).append(",")
                    .append("\"occupied\":").append(zoneOccupied)
                    .append("}");
            }
            zonesJson.append("]");

            // --- Total revenue (paid payments + posted adjustments) ---
            BigDecimal paidRevenue = paymentDao.getTotalPaidRevenue();
            BigDecimal postedAdjustments = revenueDao.getTotalPostedRevenue();
            double totalRevenue = paidRevenue.add(postedAdjustments).doubleValue();

            // --- Vehicle type counts ---
            List<Object[]> vehicleRows = bookingDao.getVehicleTypeCounts();
            int totalActive = 0;
            int cars = 0;
            int motorbikes = 0;
            for (Object[] row : vehicleRows) {
                String typeName = (String) row[0];
                int count = ((Number) row[1]).intValue();
                totalActive += count;
                if (typeName != null && typeName.toLowerCase().contains("motorbike")) {
                    motorbikes += count;
                } else {
                    cars += count;
                }
            }

            // --- Today's payments ---
            Date[] todayRange = todayDateRange();
            BigDecimal todayPaidRevenue = paymentDao.getTodayPaymentRevenue(
                    todayRange[0], todayRange[1]);
            int[] todayCounts = paymentDao.getTodayPaymentCounts(
                    todayRange[0], todayRange[1]);
            Object[] todayAdjStats = revenueDao.getTodayPostedStats(
                    todayRange[0], todayRange[1]);

            double todayAmount = todayPaidRevenue
                    .add((BigDecimal) todayAdjStats[0]).doubleValue();
            int todayTransactions = todayCounts[0] + ((Number) todayAdjStats[1]).intValue();
            int todayPaid = todayCounts[1];
            int todayUnpaid = todayCounts[2];

            // --- Write JSON ---
            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"slots\":{");
            json.append("\"total\":").append(totalSlots).append(",");
            json.append("\"occupied\":").append(occupied).append(",");
            json.append("\"reserved\":").append(reserved).append(",");
            json.append("\"available\":").append(available).append("}").append(",");
            json.append("\"totalRevenue\":").append(totalRevenue).append(",");
            json.append("\"zones\":").append(zonesJson.toString()).append(",");
            json.append("\"vehicleTypes\":{");
            json.append("\"total\":").append(totalActive).append(",");
            json.append("\"cars\":").append(cars).append(",");
            json.append("\"motorbikes\":").append(motorbikes).append("}").append(",");
            json.append("\"paymentsToday\":{");
            json.append("\"totalAmount\":").append(todayAmount).append(",");
            json.append("\"transactions\":").append(todayTransactions).append(",");
            json.append("\"paid\":").append(todayPaid).append(",");
            json.append("\"unpaid\":").append(todayUnpaid).append("}");
            json.append("}");

            out.print(json.toString());

        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print(
                    "{\"success\":false,\"message\":\"Server error.\"}");
        }
    }

    // Private helpers

    /**
     * Computes the {@code [todayStart, tomorrowStart]} date range for
     * filtering today's transactions.
     *
     * @return an array where index 0 is today at 00:00:00.000 and
     *         index 1 is tomorrow at 00:00:00.000
     */
    private Date[] todayDateRange() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date todayStart = cal.getTime();
        cal.add(Calendar.DAY_OF_MONTH, 1);
        Date tomorrowStart = cal.getTime();
        return new Date[] { todayStart, tomorrowStart };
    }
}
