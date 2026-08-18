package controller.scan;

import dao.AuditlogJpaController;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;
import utils.SmartParkingConfig;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Date;
import java.util.Scanner;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet(name = "QRScanEvidenceController", urlPatterns = { "/api/v1/scan/evidence" })
public class QRScanEvidenceController extends HttpServlet {

    private static final String EVIDENCE_ROOT = "/scan-evidence";
    private static final String EVIDENCE_DIR_KEY = "SCAN_EVIDENCE_DIR";
    private static final long MAX_IMAGE_BYTES = 4L * 1024L * 1024L;

    private final AuditlogJpaController auditLogDAO = JpaFactory.getAuditlogController();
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
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(errorJson("INVALID_TICKET", "A valid ticketId is required."));
            return;
        }

        response.getWriter().write(evidenceJson(request, ticketId));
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
        if (ticketId <= 0 || action == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(errorJson("INVALID_EVIDENCE",
                    "A valid ticketId and CHECK_IN/CHECK_OUT action are required."));
            return;
        }

        try {
            File ticketDir = ticketEvidenceDir(ticketId);
            ensureDirectory(ticketDir);

            boolean savedAny = false;
            savedAny |= saveImage(ticketDir, action, "cameraA", extractJsonValue(body, "cameraA"));
            savedAny |= saveImage(ticketDir, action, "cameraB", extractJsonValue(body, "cameraB"));
            writeMetadata(ticketDir, action);

            if (!savedAny) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(errorJson("NO_IMAGE", "No camera image was supplied."));
                return;
            }

            auditLogDAO.record(auth.staffId, "QR_SCAN_EVIDENCE_" + action, "Ticket",
                    String.valueOf(ticketId), "Saved camera evidence images");
            response.getWriter().write(evidenceJson(request, ticketId));
        } catch (IllegalArgumentException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(errorJson("INVALID_IMAGE", ex.getMessage()));
        } catch (Exception ex) {
            log("Unable to save QR scan evidence", ex);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(errorJson("EVIDENCE_SAVE_FAILED", "Unable to save scan evidence images."));
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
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

    private boolean saveImage(File ticketDir, String action, String cameraKey, String dataUrl) throws IOException {
        if (dataUrl == null || dataUrl.trim().isEmpty()) {
            return false;
        }

        String value = dataUrl.trim();
        int commaIdx = value.indexOf(',');
        if (commaIdx >= 0) {
            value = value.substring(commaIdx + 1);
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(cameraKey + " image is not valid base64.");
        }
        if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException(cameraKey + " image size is invalid.");
        }

        File target = new File(ticketDir, fileName(action, cameraKey));
        Files.write(target.toPath(), bytes);
        return true;
    }

    private void writeMetadata(File ticketDir, String action) throws IOException {
        File target = new File(ticketDir, action.toLowerCase() + ".txt");
        Files.write(target.toPath(), String.valueOf(System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));
    }

    private String evidenceJson(HttpServletRequest request, int ticketId) throws IOException {
        File ticketDir = ticketEvidenceDir(ticketId);
        File legacyTicketDir = legacyTicketEvidenceDir(ticketId);
        return "{\"success\":true,"
                + "\"ticketId\":" + ticketId + ","
                + "\"checkIn\":" + captureJson(request, ticketDir, legacyTicketDir, ticketId, "CHECK_IN") + ","
                + "\"checkOut\":" + captureJson(request, ticketDir, legacyTicketDir, ticketId, "CHECK_OUT") + "}";
    }

    private String captureJson(HttpServletRequest request, File ticketDir, File legacyTicketDir,
            int ticketId, String action) throws IOException {
        File cameraA = existingFile(ticketDir, legacyTicketDir, fileName(action, "cameraA"));
        File cameraB = existingFile(ticketDir, legacyTicketDir, fileName(action, "cameraB"));
        File metadata = existingFile(ticketDir, legacyTicketDir, action.toLowerCase() + ".txt");
        if (!cameraA.exists() && !cameraB.exists()) {
            return "null";
        }

        long capturedAt = Math.max(cameraA.exists() ? cameraA.lastModified() : 0L,
                cameraB.exists() ? cameraB.lastModified() : 0L);
        if (metadata.exists()) {
            capturedAt = Math.max(capturedAt, metadata.lastModified());
        }

        return "{\"action\":\"" + action + "\","
                + "\"ticketId\":\"" + ticketId + "\","
                + "\"capturedAt\":\"" + new Date(capturedAt).toInstant().toString() + "\","
                + "\"cameraA\":" + imageDataJson(cameraA) + ","
                + "\"cameraB\":" + imageDataJson(cameraB) + "}";
    }

    private String imageDataJson(File file) throws IOException {
        if (!file.exists()) {
            return "null";
        }
        String dataUrl = "data:image/jpeg;base64,"
                + Base64.getEncoder().encodeToString(Files.readAllBytes(file.toPath()));
        return "\"" + dataUrl + "\"";
    }

    private File ticketEvidenceDir(int ticketId) {
        String configured = SmartParkingConfig.value(EVIDENCE_DIR_KEY);
        File root = configured.isEmpty()
                ? SmartParkingConfig.tomcatDataDir("scan-evidence")
                : new File(configured);
        return new File(root, String.valueOf(ticketId));
    }

    private File legacyTicketEvidenceDir(int ticketId) {
        String rootPath = getServletContext().getRealPath(EVIDENCE_ROOT);
        if (rootPath == null || rootPath.trim().isEmpty()) {
            return new File("__legacy_scan_evidence_unavailable__");
        }
        return new File(rootPath, String.valueOf(ticketId));
    }

    private File existingFile(File primaryDir, File legacyDir, String fileName) {
        File primary = new File(primaryDir, fileName);
        if (primary.exists()) {
            return primary;
        }
        return new File(legacyDir, fileName);
    }

    private void ensureDirectory(File dir) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create evidence directory.");
        }
        if (!dir.isDirectory()) {
            throw new IOException("Evidence path is not a directory.");
        }
    }

    private String fileName(String action, String cameraKey) {
        String actionPart = "CHECK_OUT".equals(action) ? "check-out" : "check-in";
        String cameraPart = "cameraB".equals(cameraKey) ? "camera-2" : "camera-1";
        return actionPart + "-" + cameraPart + ".jpg";
    }

    private String normalizeAction(String action) {
        if (action == null) {
            return null;
        }
        String value = action.trim().toUpperCase();
        if ("CHECK_IN".equals(value) || "CHECK_OUT".equals(value)) {
            return value;
        }
        return null;
    }

    private int parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value.trim());
            return parsed > 0 ? parsed : 0;
        } catch (Exception ex) {
            return 0;
        }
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
            if (colonIdx == -1) {
                return null;
            }

            int valueStart = colonIdx + 1;
            while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
                valueStart++;
            }
            if (valueStart >= json.length()) {
                return null;
            }

            if (json.charAt(valueStart) == '"') {
                int endQuote = valueStart;
                boolean escaped = false;
                for (int i = valueStart + 1; i < json.length(); i++) {
                    char ch = json.charAt(i);
                    if (ch == '"' && !escaped) {
                        endQuote = i;
                        break;
                    }
                    escaped = ch == '\\' && !escaped;
                    if (ch != '\\') {
                        escaped = false;
                    }
                }
                if (endQuote <= valueStart) {
                    return null;
                }
                return unescapeJson(json.substring(valueStart + 1, endQuote));
            }

            int valueEnd = valueStart;
            while (valueEnd < json.length()) {
                char ch = json.charAt(valueEnd);
                if (ch == ',' || ch == '}' || ch == ']') {
                    break;
                }
                valueEnd++;
            }
            String value = json.substring(valueStart, valueEnd).trim();
            if (value.isEmpty() || "null".equalsIgnoreCase(value)) {
                return null;
            }
            return value;
        } catch (Exception ex) {
            return null;
        }
    }

    private String unescapeJson(String value) {
        return value.replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\/", "/")
                .replace("\\n", "\n")
                .replace("\\r", "\r");
    }

    private String errorJson(String code, String message) {
        return "{\"success\":false,"
                + "\"error\":\"" + escapeJson(code) + "\","
                + "\"message\":\"" + escapeJson(message) + "\"}";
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
