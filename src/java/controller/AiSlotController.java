package controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.ParkingslotJpaController;
import dao.VehicletypeJpaController;
import dto.Vehicletype;

import utils.GeminiSlotAdvisor;
import utils.HelperUtils;
import utils.JpaFactory;

/**
 * AI-powered parking slot recommendation.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/slots/ai-pick — recommends the best available slot for a
 *       given vehicle type, optionally constrained by a time window</li>
 *   <li>GET  /api/v1/slots/ai-pick — returns 405 Method Not Allowed</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "AiSlotController", urlPatterns = { "/api/v1/slots/ai-pick" })
public class AiSlotController extends BaseHttpServlet {

    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.getVehicletypeController();
    private final GeminiSlotAdvisor geminiSlotAdvisor = new GeminiSlotAdvisor();

    // ---------- CORS configuration ----------

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    // ---------- HTTP method handlers ----------

    /**
     * Handles POST requests for AI slot recommendation.
     *
     * @param request  the HTTP request containing {@code vehicleType} and
     *                 optional {@code arrivalTime} / {@code departureTime}
     * @param response the HTTP response used to write the JSON result
     * @throws IOException      if an I/O error occurs
     * @throws ServletException if a processing error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        request.setCharacterEncoding("UTF-8");
        prepareJson(response);

        String vehicleTypeInput = HelperUtils.trim(request.getParameter("vehicleType"));
        if (HelperUtils.blank(vehicleTypeInput)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Vehicle type is required.");
            return;
        }

        String requestedType = normalizeVehicleType(vehicleTypeInput);

        try {
            Integer vehicleTypeId = findVehicleTypeId(requestedType);
            if (vehicleTypeId == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Unknown vehicle type.");
                return;
            }

            Date arrival = HelperUtils.optionalDate(request.getParameter("arrivalTime"));
            Date departure = HelperUtils.optionalDate(request.getParameter("departureTime"));
            List<String[]> slots = slotDao.getAllSlotsForMap(arrival, departure, null, null);

            List<SlotCandidate> candidates = new ArrayList<SlotCandidate>();
            for (String[] slot : slots) {
                if (slot.length < 5 || !"Empty".equalsIgnoreCase(slot[3])
                        || !isSlotTypeCompatible(slot[2], requestedType)) {
                    continue;
                }
                SlotCandidate candidate = new SlotCandidate();
                candidate.slotId = HelperUtils.parseInteger(slot[0]);
                candidate.slotCode = slot[1];
                candidate.slotType = slot[2];
                candidate.areaCode = slot[4];
                if (candidate.slotId != null) {
                    candidates.add(candidate);
                }
            }

            if (candidates.isEmpty()) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "No available slot found for the selected vehicle type.");
                return;
            }

            SlotCandidate chosen = pickSlot(candidates, requestedType);

            response.getWriter().write("{\"success\":true,\"vehicleType\":\""
                    + HelperUtils.escapeJson(requestedType)
                    + "\",\"vehicleTypeId\":" + vehicleTypeId
                    + ",\"slotId\":" + chosen.slotId
                    + ",\"slotCode\":\"" + HelperUtils.escapeJson(chosen.slotCode)
                    + "\",\"slotType\":\"" + HelperUtils.escapeJson(chosen.slotType)
                    + "\",\"originalSlotType\":\"\",\"areaCode\":\""
                    + HelperUtils.escapeJson(chosen.areaCode)
                    + "\",\"strategy\":\"heuristic\"}");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Handles GET requests by returning a 405 Method Not Allowed error,
     * since the AI slot API requires POST.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @throws IOException if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        response.getWriter().write("{\"success\":false,\"message\":\"Use POST for AI slot recommendation.\"}");
    }

    // ---------- AI slot logic ----------

    /**
     * Picks the best slot using Gemini if available, otherwise falls back
     * to the first candidate.
     *
     * @param candidates the list of available slot candidates
     * @param vehicleType the normalized vehicle type name
     * @return the selected slot candidate
     */
    private SlotCandidate pickSlot(List<SlotCandidate> candidates, String vehicleType) {
        try {
            List<Integer> ids = new ArrayList<Integer>();
            StringBuilder compact = new StringBuilder();
            for (SlotCandidate c : candidates) {
                ids.add(c.slotId);
                if (compact.length() > 0) {
                    compact.append(" | ");
                }
                compact.append("id=").append(c.slotId)
                        .append(",code=").append(c.slotCode)
                        .append(",area=").append(c.areaCode);
            }
            Integer suggested = geminiSlotAdvisor.suggestSlotId(vehicleType, compact.toString(),
                    candidates.get(0).slotId, ids);
            if (suggested != null) {
                for (SlotCandidate c : candidates) {
                    if (c.slotId.equals(suggested)) {
                        return c;
                    }
                }
            }
        } catch (Exception ignored) {
            // Fall back to the first candidate when Gemini is unavailable
        }
        return candidates.get(0);
    }

    /**
     * Looks up the vehicle type ID by its normalized name.
     *
     * @param normalizedType the normalized vehicle type name
     * @return the vehicle type ID, or null if not found
     */
    private Integer findVehicleTypeId(String normalizedType) {
        List<Vehicletype> types = vehicleTypeDao.findVehicletypeEntities();
        for (Vehicletype type : types) {
            String name = normalizeVehicleType(type.getTypeName());
            if (name.equals(normalizedType)
                    || ("truck".equals(normalizedType) && "suv".equals(name))
                    || ("suv".equals(normalizedType) && "truck".equals(name))) {
                return type.getVehicleTypeId();
            }
        }
        return null;
    }

    // ---------- Private helper methods ----------

    /**
     * Normalizes a raw vehicle type string to a canonical form used
     * throughout the system (e.g. "car" → "sedan").
     *
     * @param rawType the raw vehicle type string
     * @return the normalized vehicle type name
     */
    private String normalizeVehicleType(String rawType) {
        String v = rawType == null ? "" : rawType.trim().toLowerCase();
        return "car".equals(v) ? "sedan" : v;
    }

    /**
     * Checks whether a slot type is compatible with the requested vehicle type.
     *
     * @param slotType      the slot's vehicle type designation
     * @param requestedType the requested vehicle type
     * @return true if the slot can accommodate the vehicle
     */
    private boolean isSlotTypeCompatible(String slotType, String requestedType) {
        String s = normalizeVehicleType(slotType);
        String r = normalizeVehicleType(requestedType);
        return s.equals(r)
                || ("truck".equals(r) && "suv".equals(s))
                || ("suv".equals(r) && "truck".equals(s));
    }

    // ---------- Inner types ----------

    /** A candidate parking slot for AI recommendation. */
    private static final class SlotCandidate {
        Integer slotId;
        String slotCode;
        String slotType;
        String areaCode;
    }
}
