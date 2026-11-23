package controller;

import dao.StaffJpaController;
import dao.AnalyticsJpaController;
import java.io.IOException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/** Returns valid floor, zone, vehicle-type and revenue-source filter options. */
@WebServlet(name = "AnalyticsFilterController", urlPatterns = {
    "/api/v1/reports/filters"
})
public class AnalyticsFilterController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private final AnalyticsJpaController analyticsDao =
            new AnalyticsJpaController(JpaFactory.getEntityManagerFactory());
    private final SessionManager sessions = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override protected String getAllowedMethods() { return "GET, OPTIONS"; }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessions, "admin", "manager") == null) {
            return;
        }
        try {
            JsonResponse.sendRaw(response, AnalyticsSupport.filtersJson(analyticsDao.getFilterOptions()));
        } catch (Exception exception) {
            log("Unable to load analytics filters", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load analytics filters.");
        }
    }
}
