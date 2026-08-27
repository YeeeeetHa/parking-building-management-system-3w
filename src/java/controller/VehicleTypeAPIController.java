package controller;

import dto.Vehicletype;
import utils.JpaFactory;
import dao.VehicletypeJpaController;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * VehicleTypeAPIController
 * Provides a read-only endpoint for retrieving all available vehicle types.
 * Vehicle types are classification-only; rates come from
 * /api/v1/pricing-rules/public.
 * 
 * Endpoints:
 * - GET /api/v1/vehicle-types
 */
@WebServlet(name = "VehicleTypeAPIController", urlPatterns = {"/api/v1/vehicle-types"})
public class VehicleTypeAPIController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    // Obtains the Data Access Object from the centralized factory.
    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.getVehicletypeController();

    /* ── HTTP Method Handlers ───────────────── */

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Sets response content type to JSON.
        response.setContentType("application/json;charset=UTF-8");

        // Disables client-side caching to ensure fresh data delivery.
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try {
            // Retrieves all vehicle types using the JPA generated method.
            List<Vehicletype> types = vehicleTypeDao.findVehicletypeEntities();
            
            // Builds the JSON array string for active vehicle types only.
            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Vehicletype vt : types) {
                if (vt.getIsActive() != null && !vt.getIsActive()) {
                    continue;
                }
                // Appends a comma separator between array elements.
                if (!first) {
                    json.append(',');
                }
                first = false;
                
                // Constructs individual JSON object representations for each active vehicle type.
                json.append("{")
                    .append("\"typeId\":").append(vt.getVehicleTypeId()).append(",")
                    .append("\"typeName\":\"").append(escapeJson(vt.getTypeName())).append("\",")
                    .append("\"description\":\"").append(escapeJson(vt.getDescription() != null ? vt.getDescription() : "")).append("\"")
                    .append("}");
            }
            // Finalizes the JSON array structure.
            json.append("]");

            // Writes the generated JSON payload to the HTTP response stream.
            try (PrintWriter out = response.getWriter()) {
                out.print(json.toString());
            }
        } catch (Exception e) {
            // Logs server-side exceptions during retrieval process.
            log("Unable to load vehicle types", e);
            
            // Signals an internal server error to the client.
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            try (PrintWriter out = response.getWriter()) {
                out.print("{\"error\":\"Unable to load vehicle types.\"}");
            }
        }
    }

    /* ── Internal Utilities ─────────────────── */

    private String escapeJson(String value) {
        // Handles null inputs by returning an empty string.
        if (value == null) return "";
        // Escapes backslashes and double quotes to preserve JSON formatting.
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
