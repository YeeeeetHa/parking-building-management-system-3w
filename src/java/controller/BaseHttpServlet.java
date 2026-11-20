package controller;

import java.io.IOException;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.HelperUtils;
import utils.JsonResponse;

/**
 * Abstract base class for all SmartParking controllers.
 *
 * <p>Provides shared CORS preflight handling, JSON response configuration,
 * and standardised error-writing so that individual controllers do not need
 * to duplicate these methods.</p>
 *
 * <p>Usage:
 * <pre>{@code
 * &#64;WebServlet(name = "MyController", urlPatterns = { "/api/v1/my-endpoint" })
 * public class MyController extends BaseHttpServlet {
 *     &#64;Override
 *     protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }
 *     ...
 * }
 * }</pre></p>
 *
 * @author SmartParking Team
 */
public abstract class BaseHttpServlet extends HttpServlet {

    /**
     * Returns the HTTP methods this controller supports for CORS preflight.
     * Example: {@code "GET, POST, OPTIONS"} or {@code "GET, POST, PUT, DELETE, OPTIONS"}.
     *
     * @return the comma-separated list of allowed HTTP methods
     */
    protected abstract String getAllowedMethods();

    /**
     * Handles CORS preflight requests so that browser-based clients can
     * call the endpoint from any origin.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        HelperUtils.setCorsHeaders(response, getAllowedMethods());
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /**
     * Configures the response for standard JSON output with CORS headers.
     *
     * @param response the HTTP response to configure
     */
    protected void prepareJson(HttpServletResponse response) {
        JsonResponse.prepare(response);
    }

    /**
     * Writes a standard JSON error response.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param message  the human-readable error message
     * @throws IOException if writing the response fails
     */
    protected void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        JsonResponse.error(response, status, message);
    }
}
