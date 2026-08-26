package controller.scan;

import service.QrCardService;
import service.QrCardService.CardTicket;
import service.QrCardService.QrCardException;
import service.QrPreviewService;
import service.QrPreviewService.PreviewResult;
import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.QRUtils;
import utils.SessionManager;
import java.io.IOException;
import java.util.Scanner;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet(name = "QRScanPreviewController", urlPatterns = { "/api/v1/scan/qr/preview" })
public class QRScanPreviewController extends HttpServlet {

    private static final String BOOKING_NOTE_PREFIX = "BOOKING:";

    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());
    private final QrCardService qrCardService = new QrCardService();
    private final QrPreviewService qrPreviewService = new QrPreviewService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");

        if (authenticate(request, response) == null) {
            return;
        }

        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String qrText = extractJsonValue(body, "qrText");
        QRUtils.ParsedQRCode parsed = QRUtils.parse(qrText);
        String qrCardCode = "";

        if (parsed == null) {
            QRUtils.ParsedWalkInCard parsedCard = QRUtils.parseWalkInCard(qrText);
            if (parsedCard == null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(errorJson("INVALID_QR", "Invalid QR code — could not be read.", 0));
                return;
            }
            try {
                CardTicket cardTicket = qrCardService.resolveForPreview(parsedCard);
                parsed = new QRUtils.ParsedQRCode(cardTicket.ticketId, cardTicket.ticketToken);
                qrCardCode = cardTicket.cardCode;
            } catch (QrCardException ex) {
                response.setStatus(ex.httpStatus);
                response.getWriter().write(errorJson(ex.code, ex.getMessage(), 0));
                return;
            } catch (Exception ex) {
                log("Unable to preview fixed QR card", ex);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                response.getWriter().write(errorJson("SYSTEM_UNAVAILABLE", "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.", 0));
                return;
            }
        }

        try {
            PreviewResult preview = qrPreviewService.loadPreview(parsed.getTicketId(), parsed.getToken(), qrCardCode);
            if (preview == null) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                response.getWriter().write(errorJson("TICKET_NOT_FOUND", "Ticket not found in the system.", parsed.getTicketId()));
                return;
            }
            if (preview.earlyArrival) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write(errorJson("EARLY_ARRIVAL",
                        "Check-in opens " + preview.earlyCheckInMinutes
                        + " minutes before the booked arrival time.", parsed.getTicketId()));
                return;
            }
            if (!preview.validToken) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write(errorJson("TOKEN_MISMATCH", "Invalid QR code — security token does not match.", parsed.getTicketId()));
                return;
            }

            response.getWriter().write(previewJson(preview));
        } catch (Exception ex) {
            log("Unable to preview QR scan", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write(errorJson("SYSTEM_UNAVAILABLE", "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.", parsed.getTicketId()));
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private String authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao,
                "staff", "parking_staff", "attendant");
    }

    private String previewJson(PreviewResult result) {
        return "{\"success\":true,"
                + "\"action\":\"" + escapeJson(result.action) + "\","
                + "\"message\":\"QR preview ready\","
                + "\"ticketId\":" + result.ticketId + ","
                + "\"bookingId\":" + result.bookingId + ","
                + "\"slot\":\"" + escapeJson(result.slot) + "\","
                + "\"slotStatus\":\"" + escapeJson(result.slotStatus) + "\","
                + "\"relocationRequired\":" + result.relocationRequired + ","
                + "\"qrCardCode\":\"" + escapeJson(result.qrCardCode) + "\","
                + "\"customerName\":\"" + escapeJson(result.customerName) + "\","
                + "\"licensePlate\":\"" + escapeJson(result.licensePlate) + "\","
                + "\"vehicleType\":\"" + escapeJson(result.vehicleType) + "\","
                + "\"targetTime\":\"" + escapeJson(result.targetTime) + "\","
                + "\"entryTime\":\"" + escapeJson(result.entryTime) + "\","
                + "\"exitTime\":\"" + escapeJson(result.exitTime) + "\","
                + "\"status\":\"" + escapeJson(result.status) + "\"}";
    }

    private String extractJsonValue(String json, String key) {
        if (json == null) {
            return null;
        }
        try {
            int keyIdx = json.indexOf("\"" + key + "\"");
            if (keyIdx == -1) {
                return null;
            }
            int colonIdx = json.indexOf(":", keyIdx);
            int startQuote = json.indexOf("\"", colonIdx);
            int endQuote = json.indexOf("\"", startQuote + 1);
            return json.substring(startQuote + 1, endQuote);
        } catch (Exception ex) {
            return null;
        }
    }

    private String errorJson(String code, String message, int ticketId) {
        return "{\"success\":false,"
                + "\"error\":\"" + escapeJson(code) + "\","
                + "\"message\":\"" + escapeJson(message) + "\","
                + "\"ticketId\":" + ticketId + "}";
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
