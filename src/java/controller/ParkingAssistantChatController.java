package controller;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.GeminiChatAssistant;
import utils.HelperUtils;

/**
 * Powers the Parking Assistant chatbox on customer-facing pages.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/assistant/chat — sends the user's question to the Gemini
 *       chat assistant and returns an AI-generated or local-fallback answer</li>
 *   <li>GET  /api/v1/assistant/chat — returns 405 Method Not Allowed</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "ParkingAssistantChatController", urlPatterns = { "/api/v1/assistant/chat" })
public class ParkingAssistantChatController extends BaseHttpServlet {

    private final GeminiChatAssistant chatAssistant = new GeminiChatAssistant();

    /* ── CORS configuration ────────────────── */

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles POST requests for the parking assistant chat.
     * Takes the user's message and context page, queries the Gemini chat
     * assistant, and returns the AI's response as a JSON object.
     *
     * @param request  the HTTP request containing the {@code message} and
     *                 {@code page} parameters
     * @param response the HTTP response used to write the JSON result
     * @throws IOException if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Enforces UTF-8 encoding on the incoming request payload.
        request.setCharacterEncoding("UTF-8");
        // Prepares standard JSON and CORS headers.
        prepareJson(response);

        // Extracts and sanitizes request parameters.
        String message = HelperUtils.safe(request.getParameter("message"));
        String page = HelperUtils.safe(request.getParameter("page"));

        // Validates message content existence.
        if (message.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Message is required.\"}");
            return;
        }

        try {
            // Dispatches user context to the external artificial intelligence assistant.
            String reply = chatAssistant.answerQuestion(message, page);
            
            // Formulates a successful response with the AI-generated reply.
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"reply\":\"" + HelperUtils.escapeJson(reply) + "\"}");
        } catch (Throwable ex) {
            // Logs assistant failures.
            ex.printStackTrace();
            System.err.println("[ParkingAssistantChat] ERROR: " + ex.getClass().getSimpleName()
                    + " — " + ex.getMessage());
            
            // Provides fallback server error response for assistant downtime.
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Assistant is temporarily unavailable.\"}");
        }
    }

    /**
     * Handles GET requests by returning a 405 Method Not Allowed error,
     * since the chat API requires POST.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @throws IOException if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Prepares standard JSON and CORS headers.
        prepareJson(response);
        
        // Rejects GET method with status code 405.
        response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        response.getWriter().write("{\"success\":false,\"message\":\"Use POST for assistant chat.\"}");
    }
}
