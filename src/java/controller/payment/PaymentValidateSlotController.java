package controller.payment;

import java.io.IOException;
import java.util.Date;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.Parkingslot;
import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Validates whether a specific slot is still available considering the buffer.
 */
@WebServlet(name = "PaymentValidateSlotController", urlPatterns = { "/api/v1/payment/validate-slot" })
public class PaymentValidateSlotController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        try {
            Integer slotId = PaymentSupport.parseInteger(request.getParameter("slotId"));
            String slotCode = PaymentSupport.trim(request.getParameter("slotCode"));
            Integer holdId = PaymentSupport.parseInteger(request.getParameter("holdId"));
            String holdToken = PaymentSupport.trim(request.getParameter("holdToken"));
            Date arrival = PaymentSupport.parseDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.parseDate(request.getParameter("departureTime"));
            if (slotId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "slotId, arrivalTime, and departureTime are required.");
                return;
            }
            if (!departure.after(arrival)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }

            Parkingslot slot = PaymentSupport.slotDao().findParkingslot(slotId);
            if (slot == null) {
                JsonResponse.send(response, JsonResponse.obj(
                        "available", Boolean.FALSE,
                        "reason", "This parking space no longer exists."));
                return;
            }
            if ("maintenance".equalsIgnoreCase(slot.getStatus())
                    || "out of service".equalsIgnoreCase(slot.getStatus())) {
                JsonResponse.send(response, JsonResponse.obj(
                        "available", Boolean.FALSE,
                        "reason", "This parking space is currently out of service."));
                return;
            }

            int bufferMin = 5;
            try {
                String bufStr = JpaFactory.getSystemConfigController()
                        .getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMin = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception e) {
                // fallback
            }

            EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
            try {
                Number conflicts = (Number) em.createNativeQuery(
                        "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE slot_id = ? "
                        + "AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review') "
                        + "AND target_time < DATEADD(minute, ?, ?) "
                        + "AND DATEADD(minute, -?, ?) < COALESCE(departure_time, DATEADD(hour, 2, target_time))")
                        .setParameter(1, slotId)
                        .setParameter(2, bufferMin)
                        .setParameter(3, departure)
                        .setParameter(4, bufferMin)
                        .setParameter(5, arrival)
                        .getSingleResult();
                if (conflicts != null && conflicts.longValue() > 0L) {
                    String displayCode = (slotCode != null && !slotCode.isEmpty())
                            ? slotCode : "Slot #" + slotId;
                    JsonResponse.send(response, JsonResponse.obj(
                            "available", Boolean.FALSE,
                            "reason", displayCode + " has just been booked by another customer "
                                    + "for a time that overlaps with yours. "
                                    + "Please choose a different space or adjust your times "
                                    + "so there is at least " + bufferMin + " minutes between bookings."));
                    return;
                }

                // Active slot holds block the window exactly like /payment/hold.
                // The caller's own hold (holdId/holdToken) is excluded.
                boolean ownHoldKnown = holdId != null && holdToken != null && !holdToken.isEmpty();
                String holdConflictSql = "SELECT COUNT(1) FROM dbo.Slot_hold WHERE slot_id = ? "
                        + "AND LOWER(LTRIM(RTRIM(status))) = 'active' AND hold_until > GETDATE() "
                        + "AND arrival_time < DATEADD(minute, ?, ?) "
                        + "AND DATEADD(minute, -?, ?) < departure_time "
                        + (ownHoldKnown ? "AND NOT (slot_hold_id = ? AND hold_token = ?) " : "");
                Query holdQuery = em.createNativeQuery(holdConflictSql)
                        .setParameter(1, slotId)
                        .setParameter(2, bufferMin)
                        .setParameter(3, departure)
                        .setParameter(4, bufferMin)
                        .setParameter(5, arrival);
                if (ownHoldKnown) {
                    holdQuery.setParameter(6, holdId);
                    holdQuery.setParameter(7, holdToken);
                }
                Number holdConflicts = (Number) holdQuery.getSingleResult();
                if (holdConflicts != null && holdConflicts.longValue() > 0L) {
                    String displayCode = (slotCode != null && !slotCode.isEmpty())
                            ? slotCode : "Slot #" + slotId;
                    JsonResponse.send(response, JsonResponse.obj(
                            "available", Boolean.FALSE,
                            "reason", displayCode + " is temporarily held by another customer "
                                    + "for a time that overlaps with yours. "
                                    + "Please choose a different space or try again in a few minutes."));
                    return;
                }
            } finally {
                em.close();
            }

            JsonResponse.send(response, JsonResponse.obj(
                    "available", Boolean.TRUE,
                    "message", "This parking space is available for your selected time."));
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
