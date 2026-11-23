package controller;

import dto.Vehicletype;
import utils.JpaFactory;
import utils.JsonResponse;
import dao.VehicletypeJpaController;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * VehicleTypeAPIController
 * Provides a read-only endpoint for retrieving all available vehicle types.
 * Vehicle types are classification-only; rates come from
 * /api/v1/public/pricing-rules.
 * 
 * Endpoints:
 * - GET /api/v1/public/vehicle-types
 */
@WebServlet(name = "VehicleTypeAPIController", urlPatterns = {"/api/v1/public/vehicle-types"})
public class VehicleTypeAPIController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    // Obtains the Data Access Object from the centralized factory.
    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.get(VehicletypeJpaController.class);

    /* ── HTTP Method Handlers ───────────────── */

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Disables client-side caching to ensure fresh data delivery.
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try {
            // Retrieves all vehicle types using the JPA generated method.
            List<Vehicletype> types = vehicleTypeDao.findVehicletypeEntities();
            List<Object> items = new ArrayList<>();
            for (Vehicletype vt : types) {
                if (vt.getIsActive() != null && !vt.getIsActive()) {
                    continue;
                }
                items.add(JsonResponse.obj(
                        "typeId", vt.getVehicleTypeId(),
                        "typeName", JsonResponse.str(vt.getTypeName()),
                        "description", JsonResponse.str(vt.getDescription())));
            }

            // Writes the generated JSON payload to the HTTP response stream.
            JsonResponse.send(response, items);
        } catch (Exception e) {
            // Logs server-side exceptions during retrieval process.
            log("Unable to load vehicle types", e);

            // Signals an internal server error to the client.
            JsonResponse.send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    JsonResponse.obj("error", "Unable to load vehicle types."));
        }
    }
}
