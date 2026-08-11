package controller;

import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Redirects legacy URLs to the React SPA home page.
 *
 * <p>Endpoints: GET /dashboard and GET /home both redirect to the
 * React home page at {@code /}. Dashboard data is provided separately
 * by {@code /api/v1/staff/dashboard}; this servlet deliberately performs
 * no database access.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "DashboardController", urlPatterns = { "/dashboard", "/home" })
public class DashboardController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles GET requests for legacy dashboard and home URLs.
     * Redirects the user to the React SPA home page.
     * 
     * @param request  the HTTP request
     * @param response the HTTP response
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            // Redirects to the root path representing the single page application.
            response.sendRedirect("/");
        } catch (IOException exception) {
            // Logs redirection failure.
            log("Unable to redirect the legacy request.", exception);
            
            // Verifies response commitment state before issuing error status.
            if (!response.isCommitted()) {
                // Sends internal server error to the client.
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to load the page.");
            }
        }
    }
}
