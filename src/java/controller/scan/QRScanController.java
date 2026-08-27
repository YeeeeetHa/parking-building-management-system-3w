package controller.scan;

import dao.AuditlogJpaController;
import dao.StaffJpaController;
import dao.TicketJpaController;
import service.QrCardService;
import service.QrCardService.WalkInCardScan;
import service.QrCardService.QrCardException;
import utils.AuthUtils;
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
        response.setContentType("application/json;charset=UTF-8");

        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String qrText = extractJsonValue(body, "qrText");
        String observedPlate = extractJsonValue(body, "observedPlate");
        String observedSlot = extractJsonValue(body, "observedSlot");
        String observedVehicleType = extractJsonValue(body, "observedVehicleType");
        String scanDecision = extractJsonValue(body, "scanDecision");
        QRUtils.ParsedQRCode parsed = QRUtils.parse(qrText);
        WalkInCardScan cardScan = null;
        if (parsed == null) {
            QRUtils.ParsedWalkInCard parsedCard = QRUtils.parseWalkInCard(qrText);
            if (parsedCard == null) {
                auditLogDAO.record(auth.staffId, "QR_SCAN_FAILED", "Ticket", null,
                        "INVALID_QR - Invalid QR code");
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(errorJson("INVALID_QR", "Invalid QR code", 0));
                return;
            }
            try {
                WalkInCardScan scan = qrCardService.resolveForScan(parsedCard);
                cardScan = scan;
                parsed = new QRUtils.ParsedQRCode(cardScan.ticketId, cardScan.ticketToken);
            } catch (QrCardException ex) {
                auditLogDAO.record(auth.staffId, "QR_SCAN_FAILED", "QR_card", parsedCard.getCardCode(),
                        ex.code + " - " + ex.getMessage());
                response.setStatus(ex.httpStatus);
                response.getWriter().write(errorJson(ex.code, ex.getMessage(), 0));
                return;
            } catch (Exception ex) {
                log("Unable to resolve fixed walk-in QR card", ex);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                response.getWriter().write(errorJson("SYSTEM_UNAVAILABLE",
                        "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.",
                        0));
                return;
            }
        }

        try {
            TicketJpaController.ScanResult result = ticketDao.processQrScan(
                    parsed.getTicketId(), parsed.getToken(), auth.staffId, observedPlate, observedSlot,
                    observedVehicleType, scanDecision);
            if (result.isSuccess() && "CHECK_OUT".equals(result.getAction()) && cardScan != null) {
                qrCardService.releaseCard(cardScan, auth.staffId);
            }
            recordQrScan(auth.staffId, result);

            response.setStatus(result.getHttpStatus());
            if (result.isSuccess()) {
                response.getWriter().write("{\"success\":true,"
                        + "\"action\":\"" + escapeJson(result.getAction()) + "\","
                        + "\"message\":\"" + escapeJson(result.getMessage()) + "\","
                        + "\"ticketId\":" + result.getTicketId() + ","
                        + "\"bookingId\":" + result.getBookingId() + ","
                        + "\"slot\":\"" + escapeJson(result.getSlot()) + "\","
                        + "\"qrCardCode\":\"" + escapeJson(cardScan != null ? cardScan.cardCode : "") + "\","
                        + "\"customerName\":\"" + escapeJson(result.getCustomerName()) + "\","
                        + "\"licensePlate\":\"" + escapeJson(result.getLicensePlate()) + "\","
                        + "\"vehicleType\":\"" + escapeJson(result.getVehicleType()) + "\","
                        + "\"targetTime\":\"" + escapeJson(result.getTargetTime()) + "\","
                        + "\"entryTime\":\"" + escapeJson(result.getEntryTime()) + "\","
                        + "\"exitTime\":\"" + escapeJson(result.getExitTime()) + "\","
                        + "\"status\":\"" + escapeJson(result.getStatus()) + "\","
                        + "\"parkingFee\":" + (result.getParkingFee() != null ? result.getParkingFee() : "null") + ","
                        + "\"overdueFee\":" + (result.getOverdueFee() != null ? result.getOverdueFee() : "null") + ","
                        + "\"overstayMinutes\":" + result.getOverstayMinutes() + ","
                        + "\"nextBookingExists\":" + result.isNextBookingExists() + ","
                        + "\"debtCreated\":" + result.isDebtCreated() + ","
                        + "\"debtId\":" + (result.getDebtId() != null ? result.getDebtId() : "null") + ","
                        + "\"dueAt\":\"" + escapeJson(result.getDueAt()) + "\","
                        + "\"debtAmount\":" + (result.getDebtAmount() != null ? result.getDebtAmount() : "null") + ","
                        + "\"accountCustomer\":" + result.isAccountCustomer() + ","
                        + "\"refundAmount\":" + (result.getRefundAmount() != null ? result.getRefundAmount() : "null") + ","
                        + "\"creditAmount\":" + (result.getCreditAmount() != null ? result.getCreditAmount() : "null") + ","
                        + "\"slotMismatch\":" + result.isSlotMismatch() + ","
                        + "\"actualSlot\":\"" + escapeJson(result.getActualSlot() != null ? result.getActualSlot() : "") + "\","
                        + "\"refundPercent\":" + result.getRefundPercent() + "}");
            } else {
                response.getWriter().write("{\"success\":false,"
                        + "\"error\":\"" + escapeJson(result.getErrorCode()) + "\","
                        + "\"action\":\"" + escapeJson(result.getAction()) + "\","
                        + "\"message\":\"" + escapeJson(result.getMessage()) + "\","
                        + "\"ticketId\":" + result.getTicketId() + ","
                        + "\"bookingId\":" + result.getBookingId() + ","
                        + "\"slot\":\"" + escapeJson(result.getSlot()) + "\","
                        + "\"qrCardCode\":\"" + escapeJson(cardScan != null ? cardScan.cardCode : "") + "\","
                        + "\"customerName\":\"" + escapeJson(result.getCustomerName()) + "\","
                        + "\"licensePlate\":\"" + escapeJson(result.getLicensePlate()) + "\","
                        + "\"vehicleType\":\"" + escapeJson(result.getVehicleType()) + "\","
                        + "\"paymentMethod\":\"" + escapeJson(result.getPaymentMethod()) + "\","
                        + "\"monthlyPass\":" + result.isMonthlyPass() + ","
                        + "\"targetTime\":\"" + escapeJson(result.getTargetTime()) + "\","
                        + "\"entryTime\":\"" + escapeJson(result.getEntryTime()) + "\","
                        + "\"exitTime\":\"" + escapeJson(result.getExitTime()) + "\","
                        + "\"status\":\"" + escapeJson(result.getStatus()) + "\","
                        + "\"parkingFee\":" + (result.getParkingFee() != null ? result.getParkingFee() : "null") + ","
                        + "\"overdueFee\":" + (result.getOverdueFee() != null ? result.getOverdueFee() : "null") + ","
                        + "\"accountCustomer\":" + result.isAccountCustomer() + ","
                        + "\"refundAmount\":" + (result.getRefundAmount() != null ? result.getRefundAmount() : "null") + ","
                        + "\"creditAmount\":" + (result.getCreditAmount() != null ? result.getCreditAmount() : "null") + ","
                        + "\"slotMismatch\":" + result.isSlotMismatch() + ","
                        + "\"actualSlot\":\"" + escapeJson(result.getActualSlot() != null ? result.getActualSlot() : "") + "\","
                        + "\"refundPercent\":" + result.getRefundPercent() + "}");
            }
        } catch (Exception ex) {
            log("QR scan failed because the parking database is unavailable", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write(errorJson("SYSTEM_UNAVAILABLE",
                    "Parking service is temporarily offline. Do not open the barrier; retry or use the manual outage procedure.",
                    parsed.getTicketId()));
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

    private static class AuthContext {
        private final int staffId;

        private AuthContext(int staffId) {
            this.staffId = staffId;
        }
    }
}
