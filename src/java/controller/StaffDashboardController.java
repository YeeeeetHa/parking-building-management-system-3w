package controller;

import dao.AnalyticsFilter;
import dao.AnalyticsJpaController;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Filterable operational dashboard backed by real slot, session, customer,
 * vehicle, settled-payment, adjustment, and monthly-pass data.
 */
@WebServlet(name = "StaffDashboardController", urlPatterns = { "/api/v1/staff/dashboard" })
public class StaffDashboardController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final AnalyticsJpaController analyticsDao =
            new AnalyticsJpaController(JpaFactory.getEntityManagerFactory());
    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());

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
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessions,
                "manager", "staff", "attendant") == null) {
            return;
        }
        try {
            AnalyticsFilter filter = AnalyticsSupport.parseFilter(request);
            JsonResponse.sendRaw(response, AnalyticsSupport.dashboardJson(
                    analyticsDao.getDashboard(filter)));
        } catch (IllegalArgumentException exception) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, exception.getMessage());
        } catch (Exception exception) {
            log("Unable to generate dashboard analytics", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load dashboard data.");
        }
    }
}
