package controller.scan;

import dao.AuditlogJpaController;
import dao.TicketJpaController;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;
import utils.SmartParkingConfig;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Scanner;
import javax.persistence.EntityManager;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Stores and retrieves the customer face photo captured at the gate.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/scan/face — save the customer face at CHECK_IN or CHECK_OUT</li>
 *   <li>GET  /api/v1/scan/face?ticketId= — return the stored face photo</li>
 * </ul>
 * Images are written to disk under the scan-evidence directory; only the disk
 * path is persisted to {@code Ticket.face_image_path} (check-in) or
 * {@code Ticket.entry_image_url} (check-out face).</p>
 */
@WebServlet(name = "FaceCaptureController", urlPatterns = { "/api/v1/scan/face" })
public class FaceCaptureController extends HttpServlet {

    private static final long MAX_IMAGE_BYTES = 4L * 1024L * 1024L;
    private static final String EVIDENCE_DIR_KEY = "SCAN_EVIDENCE_DIR";

    private final AuditlogJpaController auditLogDAO = JpaFactory.getAuditlogController();
    private final TicketJpaController ticketDao = JpaFactory.getTicketController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");

        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        int ticketId = parsePositiveInt(request.getParameter("ticketId"));
        if (ticketId <= 0) {
            int bookingId = parsePositiveInt(request.getParameter("bookingId"));
            if (bookingId > 0) {
                ticketId = findTicketIdByBooking(bookingId);
            }
        }
        if (ticketId <= 0) {
            ticketId = findLatestTicketId(request.getParameter("email"),
                    request.getParameter("licensePlate"));
        }
        if (ticketId <= 0) {
            response.getWriter().write("{\"success\":true,\"ticketId\":null,"
                    + "\"checkInFace\":null,\"checkOutFace\":null,\"checkOutExit\":null}");
            return;
        }

        try {
            response.getWriter().write(faceJson(ticketId));
        } catch (Exception ex) {
            log("Unable to load face photo", ex);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(errorJson("FACE_LOAD_FAILED", "Unable to load the face photo."));
        }
    }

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

        int ticketId = parsePositiveInt(extractJsonValue(body, "ticketId"));
        String action = normalizeAction(extractJsonValue(body, "action"));
        String image = extractJsonValue(body, "image");
        if (ticketId <= 0 || action == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(errorJson("INVALID_FACE",
                    "A valid ticketId and CHECK_IN/CHECK_OUT action are required."));
            return;
        }

        try {
            byte[] bytes = decodeImage(image);
            if (bytes == null || bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(errorJson("INVALID_IMAGE", "Face image is missing or too large."));
                return;
            }

            File ticketDir = ticketEvidenceDir(ticketId);
            ensureDirectory(ticketDir);
            File target = new File(ticketDir, fileName(action));
            Files.write(target.toPath(), bytes);

            updateTicketImagePath(ticketId, action, target.getAbsolutePath());
            insertParkingLog(ticketId, auth.staffId, "FACE_CAPTURED",
                    "CHECK_IN".equals(action) ? "Check-in face photo saved"
                            : "Check-out face photo saved");
            auditLogDAO.record(auth.staffId, "FACE_CAPTURED_" + action, "Ticket",
                    String.valueOf(ticketId), "Saved customer face photo at "
                            + ("CHECK_IN".equals(action) ? "check-in" : "check-out"));

            response.getWriter().write(faceJson(ticketId));
        } catch (IllegalArgumentException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(errorJson("INVALID_IMAGE", ex.getMessage()));
        } catch (Exception ex) {
            log("Unable to save face photo", ex);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(errorJson("FACE_SAVE_FAILED", "Unable to save the face photo."));
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private void updateTicketImagePath(int ticketId, String action, String absolutePath) {
        EntityManager em = ticketDao.getEntityManager();
        try {
            em.getTransaction().begin();
            if ("CHECK_IN".equals(action)) {
                em.createNativeQuery("UPDATE dbo.Ticket SET face_image_path = ? WHERE ticket_id = ?")
                        .setParameter(1, absolutePath).setParameter(2, ticketId).executeUpdate();
            } else {
                em.createNativeQuery("UPDATE dbo.Ticket SET entry_image_url = ? WHERE ticket_id = ?")
                        .setParameter(1, absolutePath).setParameter(2, ticketId).executeUpdate();
            }
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    private void insertParkingLog(int ticketId, int staffId, String event, String note) {
        EntityManager em = ticketDao.getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery(
                    "INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "VALUES (?,?,?,SYSDATETIME(),?)")
                    .setParameter(1, ticketId).setParameter(2, staffId)
                    .setParameter(3, event).setParameter(4, note).executeUpdate();
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    private String faceJson(int ticketId) throws IOException {
        File checkIn = new File(ticketEvidenceDir(ticketId), fileName("CHECK_IN"));
        File checkOut = new File(ticketEvidenceDir(ticketId), fileName("CHECK_OUT"));
        if (!checkOut.exists()) {
            checkOut = new File(ticketEvidenceDir(ticketId), "check-out-exit.jpg");
        }
        String checkOutJson = imageDataJson(checkOut);
        return "{\"success\":true,\"ticketId\":" + ticketId
                + ",\"checkInFace\":" + imageDataJson(checkIn)
                + ",\"checkOutFace\":" + checkOutJson
                + ",\"checkOutExit\":" + checkOutJson + "}";
    }

    private int findTicketIdByBooking(int bookingId) {
        if (bookingId <= 0) return 0;
        EntityManager em = ticketDao.getEntityManager();
        try {
            javax.persistence.Query query = em.createNativeQuery(
                    "SELECT TOP 1 ticket_id FROM dbo.Ticket WHERE booking_id = ?1 ORDER BY ticket_id DESC");
            query.setParameter(1, bookingId);
            java.util.List rows = query.setMaxResults(1).getResultList();
            return rows.isEmpty() ? 0 : ((Number) rows.get(0)).intValue();
        } catch (Exception ex) {
            return 0;
        } finally {
            em.close();
        }
    }

    /** Resolves the newest matching gate session, preferring one with retained imagery. */
    private int findLatestTicketId(String email, String licensePlate) {
        String normalizedEmail = trimToNull(email);
        if (normalizedEmail != null) {
            normalizedEmail = normalizedEmail.toLowerCase(java.util.Locale.ROOT);
        }
        String normalizedPlate = trimToNull(licensePlate);
        if (normalizedPlate != null) {
            normalizedPlate = normalizedPlate.toUpperCase(java.util.Locale.ROOT)
                    .replaceAll("[^A-Z0-9]", "");
        }
        if (normalizedEmail == null && normalizedPlate == null) return 0;

        StringBuilder where = new StringBuilder();
        java.util.List<Object> parameters = new java.util.ArrayList<Object>();
        if (normalizedEmail != null) {
            where.append("LOWER(COALESCE(NULLIF(LTRIM(RTRIM(b.customer_email)),''), "
                    + "NULLIF(LTRIM(RTRIM(c.email)),''))) = ?");
            parameters.add(normalizedEmail);
        }
        if (normalizedPlate != null) {
            if (where.length() > 0) where.append(" OR ");
            where.append("UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(COALESCE("
                    + "t.license_plate_snapshot,b.license_plate,v.license_plate,''))),'-',''),' ',''),'.','')) = ?");
            parameters.add(normalizedPlate);
        }

        EntityManager em = ticketDao.getEntityManager();
        try {
            javax.persistence.Query query = em.createNativeQuery(
                    "SELECT TOP 1 t.ticket_id FROM dbo.Ticket t "
                    + "LEFT JOIN dbo.Booking b ON b.booking_id = t.booking_id "
                    + "LEFT JOIN dbo.Vehicle v ON v.vehicle_id = t.vehicle_id "
                    + "LEFT JOIN dbo.Customer c ON c.customer_id = COALESCE(b.customer_id,v.customer_id) "
                    + "WHERE (" + where + ") "
                    + "ORDER BY CASE WHEN t.face_image_path IS NOT NULL OR t.entry_image_url IS NOT NULL "
                    + "THEN 0 ELSE 1 END, COALESCE(t.check_out_time,t.entry_time) DESC, t.ticket_id DESC");
            for (int index = 0; index < parameters.size(); index++) {
                query.setParameter(index + 1, parameters.get(index));
            }
            java.util.List rows = query.setMaxResults(1).getResultList();
            return rows.isEmpty() ? 0 : ((Number) rows.get(0)).intValue();
        } finally {
            em.close();
        }
    }

    private String imageDataJson(File file) throws IOException {
        if (file == null || !file.exists()) {
            return "null";
        }
        return "\"data:image/jpeg;base64,"
                + Base64.getEncoder().encodeToString(Files.readAllBytes(file.toPath())) + "\"";
    }

    private byte[] decodeImage(String dataUrl) {
        if (dataUrl == null || dataUrl.trim().isEmpty()) {
            return null;
        }
        String value = dataUrl.trim();
        int commaIdx = value.indexOf(',');
        if (commaIdx >= 0) {
            value = value.substring(commaIdx + 1);
        }
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Face image is not valid base64.");
        }
    }

    private File ticketEvidenceDir(int ticketId) {
        String configured = SmartParkingConfig.value(EVIDENCE_DIR_KEY);
        File root = configured.isEmpty()
                ? SmartParkingConfig.tomcatDataDir("scan-evidence")
                : new File(configured);
        return new File(root, String.valueOf(ticketId));
    }

    private void ensureDirectory(File dir) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create face-image directory.");
        }
        if (!dir.isDirectory()) {
            throw new IOException("Face-image path is not a directory.");
        }
    }

    private String fileName(String action) {
        return "CHECK_OUT".equals(action) ? "check-out-face.jpg" : "check-in-face.jpg";
    }

    private String normalizeAction(String action) {
        if (action == null) {
            return null;
        }
        String value = action.trim().toUpperCase();
        return "CHECK_IN".equals(value) || "CHECK_OUT".equals(value) ? value : null;
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, staffDao,
                "admin", "manager", "staff", "parking_staff", "attendant");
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

    private int parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value.trim());
            return parsed > 0 ? parsed : 0;
        } catch (Exception ex) {
            return 0;
        }
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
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

    private String errorJson(String code, String message) {
        return "{\"success\":false,\"error\":\"" + escapeJson(code)
                + "\",\"message\":\"" + escapeJson(message) + "\"}";
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    private static final class AuthContext {
        private final int staffId;

        private AuthContext(int staffId) {
            this.staffId = staffId;
        }
    }
}
