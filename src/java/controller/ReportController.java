package controller;

import dao.AnalyticsFilter;
import dao.AnalyticsJpaController;
import java.io.IOException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/** Supplies filterable manager analytics and historical reports. */
@WebServlet(name = "ReportController", urlPatterns = {
    "/ReportController", "/api/v1/admin/reports"
})
public class ReportController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private final AnalyticsJpaController analyticsDao =
            new AnalyticsJpaController(JpaFactory.getEntityManagerFactory());
    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void do    @Override protected String getAllowedMethods() { return "GET, OPTIONS"; }doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessions, "manager") == null) {
            return;
        }
        try {
            AnalyticsFilter filter = AnalyticsSupport.parseFilter(request);
            JsonResponse.sendRaw(response, AnalyticsSupport.reportJson(
                    analyticsDao.getReport(filter, request.getParameter("compareMode"),
                            request.getParameter("compareFirst"), request.getParameter("compareSecond"))));
        } catch (IllegalArgumentException exception) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, exception.getMessage());
        } catch (Exception exception) {
            log("Unable to generate analytics report", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to generate the report.");
        }
    }
}
