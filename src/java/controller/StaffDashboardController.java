package controller;

import dao.StaffJpaController;
import dao.AnalyticsFilter;
import dao.AnalyticsJpaController;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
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
@WebServlet(name = "StaffDashboardController", urlPatterns = { "/api/v1/dashboard/staff" })
public class StaffDashboardController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private final AnalyticsJpaController analyticsDao =
            new AnalyticsJpaController(JpaFactory.getEntityManagerFactory());
    private final SessionManager sessions = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override protected String getAllowedMethods() { return "GET, OPTIONS"; }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessions,
                "admin", "manager", "staff", "attendant") == null) {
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
