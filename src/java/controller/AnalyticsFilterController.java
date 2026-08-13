package controller;

import dao.AnalyticsJpaController;
import java.io.IOException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

/** Returns valid floor, zone, vehicle-type and revenue-source filter options. */
@WebServlet(name = "AnalyticsFilterController", urlPatterns = {
    "/api/v1/admin/analytics/filters"
})
public class AnalyticsFilterController extends HttpServlet {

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
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        if (AuthUtils.requireRole(request, response, sessions, "admin", "manager") == null) {
            return;
        }
        try {
            response.getWriter().print(AnalyticsSupport.filtersJson(analyticsDao.getFilterOptions()));
        } catch (Exception exception) {
            log("Unable to load analytics filters", exception);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print(
                    "{\"success\":false,\"message\":\"Unable to load analytics filters.\"}");
        }
    }
}
