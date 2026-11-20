package controller;

import dao.SystemConfigJpaController;
import java.io.IOException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Provides a public endpoint for the frontend to check whether the
 * Global Booking Gate Maintenance Lock is active.
 *
 * <p>Endpoint: GET /api/v1/public/maintenance-status</p>
 *
 * <p>Returns {@code {"maintenanceMode": true}} or
 * {@code {"maintenanceMode": false}}. No authentication is required.</p>
 */
@WebServlet(name = "MaintenanceStatusController", urlPatterns = { "/api/v1/public/maintenance-status" })
public class MaintenanceStatusController extends HttpServlet {

    private final SystemConfigJpaController configDao = JpaFactory.getSystemConfigController();

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String value = configDao.getValue("MAINTENANCE_MODE");
            boolean active = "TRUE".equalsIgnoreCase(value != null ? value.trim() : "");
            JsonResponse.send(response, JsonResponse.obj("maintenanceMode", Boolean.valueOf(active)));
        } catch (Exception exception) {
            log("Unable to read maintenance mode status", exception);
            JsonResponse.send(response, JsonResponse.obj("maintenanceMode", Boolean.FALSE));
        }
    }
}
