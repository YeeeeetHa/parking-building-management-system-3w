package controller.scan;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dao.AuditlogJpaController;
import dao.TicketJpaController;
import service.QrCardService;
import service.QrCardService.WalkInCardScan;
import service.QrCardService.QrCardException;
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

@WebServlet(name = "QRScanController", urlPatterns = { "/api/v1/scan/qr" })
public class QRScanController extends HttpServlet {

    private final AuditlogJpaController auditLogDAO = JpaFactory.getAuditlogController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());
    private final TicketJpaController ticketDao = JpaFactory.getTicketController();
    private final QrCardService qrCardService = new QrCardService();

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles POST requests for QR scanning at entry/exit barriers.
     * Authenticates the staff member, parses the QR code and observed data,
     * processes the scan through the TicketDAO, and returns the result.
     * 
     * @param request  the HTTP request containing the scanned JSON body
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);

        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        JsonObject bodyObj = JsonResponse.parseObject(body);
        String qrText = JsonResponse.jsonString(bodyObj, "qrText");
        String observedSlot = JsonResponse.jsonString(bodyObj, "observedSlot");
        String observedVehicleType = JsonResponse.jsonString(bodyObj, "observedVehicleType");
        String scanDecision = JsonResponse.jsonString(bodyObj, "scanDecision");
        QRUtils.ParsedQRCode parsed = QRUtils.parse(qrText);
        WalkInCardScan cardScan = null;
        if (parsed == null) {
            QRUtils.ParsedWalkInCard parsedCard = QRUtils.parseWalkInCard(qrText);
            if (parsedCard == null) {
                auditLogDAO.record(auth.staffId, "QR_SCAN_FAILED", "Ticket", null,
                        "INVALID_QR - Invalid QR code");
                JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_QR", "Invalid QR code", "ticketId", 0);
                return;
            }
            try {
                WalkInCardScan scan = qrCardService.resolveForScan(parsedCard);
                cardScan = scan;
                parsed = new QRUtils.ParsedQRCode(cardScan.ticketId, cardScan.ticketToken);
            } catch (QrCardException ex) {
                auditLogDAO.record(auth.staffId, "QR_SCAN_FAILED", "QR_card", parsedCard.getCardCode(),
                        ex.code + " - " + ex.getMessage());
                JsonResponse.errorKey(response, ex.httpStatus, ex.code, ex.getMessage(), "ticketId", 0);
                return;
            } catch (Exception ex) {
                log("Unable to resolve fixed walk-in QR card", ex);
                JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                        "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.",
                        "ticketId", 0);
                return;
            }
        }

        try {
            TicketJpaController.ScanResult result = ticketDao.processQrScan(
                    parsed.getTicketId(), parsed.getToken(), auth.staffId, observedSlot,
                    observedVehicleType, scanDecision);
            if (result.isSuccess() && "CHECK_OUT".equals(result.getAction()) && cardScan != null) {
                qrCardService.releaseCard(cardScan, auth.staffId);
            }
            recordQrScan(auth.staffId, result);
            writeScanResult(response, result, cardScan);
        } catch (Exception ex) {
            log("QR scan failed because the parking database is unavailable", ex);
            JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.",
                    "ticketId", parsed.getTicketId());
        }
    }

    /**
     * Handles OPTIONS requests for CORS preflight checks.
     * 
     * @param request  the HTTP request
     * @param response the HTTP response to set CORS headers on
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Internal Utilities ─────────────────── */

    /**
     * Authenticates the request by checking for a valid staff token in the
     * Authorization header.
     * Requires the user to be an operational staff member (staff, parking_staff,
     * or attendant).
     * 
     * @param request  the HTTP request
     * @param response the HTTP response
     * @return an AuthContext containing the staff ID if authenticated, or null if
     *         unauthorized
     * @throws IOException if an I/O error occurs or the staff ID is invalid
     */
    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, staffDao,
                "staff", "parking_staff", "attendant");
        if (token == null) {
            return null;
        }

        String staffId = staffDao.getStaffIdByToken(token);
        try {
            return new AuthContext(Integer.parseInt(staffId));
        } catch (Exception ex) {
            throw new IOException("Authenticated staff id is invalid", ex);
        }
    }

    /**
     * Records the outcome of a QR scan in the audit log.
     * 
     * @param staffId the ID of the staff member performing the scan
     * @param result  the result of the QR scan process
     */
    private void recordQrScan(int staffId, TicketJpaController.ScanResult result) {
        String action = result.isSuccess() ? "QR_SCAN_" + result.getAction() : "QR_SCAN_FAILED";
        String detail = result.isSuccess()
                ? result.getMessage() + " slot=" + result.getSlot()
                : result.getErrorCode() + " - " + result.getMessage();
                
        auditLogDAO.record(staffId, action, "Ticket", String.valueOf(result.getTicketId()), detail);
    }

    private void writeScanResult(HttpServletResponse response, TicketJpaController.ScanResult result,
            WalkInCardScan cardScan) throws IOException {
        JsonObject tree = JsonResponse.toTree(result).getAsJsonObject();
        tree.remove("httpStatus");
        JsonElement errCode = tree.remove("errorCode");
        for (String key : new String[] { "action", "message", "slot", "customerName", "licensePlate",
                "vehicleType", "targetTime", "entryTime", "exitTime", "status", "dueAt",
                "paymentMethod", "actualSlot" }) {
            if (tree.has(key) && tree.get(key).isJsonNull()) {
                tree.addProperty(key, "");
            }
        }
        if (result.isSuccess()) {
            tree.remove("paymentMethod");
            tree.remove("monthlyPass");
        } else {
            tree.addProperty("error", errCode != null && errCode.isJsonPrimitive() ? errCode.getAsString() : "");
            for (String key : new String[] { "overstayMinutes", "nextBookingExists", "debtCreated",
                    "debtId", "dueAt", "debtAmount" }) {
                tree.remove(key);
            }
        }
        tree.addProperty("qrCardCode", cardScan != null ? cardScan.cardCode : "");
        tree.addProperty("refundPercent", 0);
        JsonResponse.send(response, result.getHttpStatus(), tree);
    }

    private static class AuthContext {
        private final int staffId;

        private AuthContext(int staffId) {
            this.staffId = staffId;
        }
    }
}
