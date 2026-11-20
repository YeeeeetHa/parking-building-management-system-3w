package controller.scan;

import com.google.gson.JsonObject;
import service.QrCardService;
import service.QrCardService.CardTicket;
import service.QrCardService.QrCardException;
import service.QrPreviewService;
import service.QrPreviewService.PreviewResult;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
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

    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());
    private final QrCardService qrCardService = new QrCardService();
    private final QrPreviewService qrPreviewService = new QrPreviewService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);

        if (authenticate(request, response) == null) {
            return;
        }

        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String qrText = JsonResponse.jsonString(body, "qrText");
        QRUtils.ParsedQRCode parsed = QRUtils.parse(qrText);
        String qrCardCode = "";

        if (parsed == null) {
            QRUtils.ParsedWalkInCard parsedCard = QRUtils.parseWalkInCard(qrText);
            if (parsedCard == null) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_QR", "Invalid QR code — could not be read.", "ticketId", 0);
                return;
            }
            try {
                CardTicket cardTicket = qrCardService.resolveForPreview(parsedCard);
                parsed = new QRUtils.ParsedQRCode(cardTicket.ticketId, cardTicket.ticketToken);
                qrCardCode = cardTicket.cardCode;
            } catch (QrCardException ex) {
                JsonResponse.errorKey(response, ex.httpStatus, ex.code, ex.getMessage(), "ticketId", 0);
                return;
            } catch (Exception ex) {
                log("Unable to preview fixed QR card", ex);
                JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                        "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.",
                        "ticketId", 0);
                return;
            }
        }

        try {
            PreviewResult preview = qrPreviewService.loadPreview(parsed.getTicketId(), parsed.getToken(), qrCardCode);
            if (preview == null) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "TICKET_NOT_FOUND",
                        "Ticket not found in the system.", "ticketId", parsed.getTicketId());
                return;
            }
            if (preview.earlyArrival) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_CONFLICT, "EARLY_ARRIVAL",
                        "Check-in opens " + preview.earlyCheckInMinutes + " minutes before the booked arrival time.",
                        "ticketId", parsed.getTicketId());
                return;
            }
            if (!preview.validToken) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_FORBIDDEN, "TOKEN_MISMATCH",
                        "Invalid QR code — security token does not match.", "ticketId", parsed.getTicketId());
                return;
            }

            JsonObject tree = JsonResponse.toTree(preview).getAsJsonObject();
            tree.remove("validToken");
            tree.remove("earlyArrival");
            tree.remove("earlyCheckInMinutes");
            for (String key : tree.keySet()) {
                if (tree.get(key).isJsonNull()) {
                    tree.addProperty(key, "");
                }
            }
            tree.addProperty("success", true);
            tree.addProperty("message", "QR preview ready");
            JsonResponse.send(response, tree);
        } catch (Exception ex) {
            log("Unable to preview QR scan", ex);
            JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.",
                    "ticketId", parsed.getTicketId());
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
}
