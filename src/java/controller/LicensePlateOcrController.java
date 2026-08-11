package controller;

import dao.AuditlogJpaController;
import service.LicensePlateOcrService;
import service.LicensePlateOcrService.OcrResult;
import service.OcrPersistenceService;
import service.OcrPersistenceService.TicketContext;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.ParkingExceptionPolicy;
import utils.SessionManager;
import utils.SmartParkingConfig;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 6L * 1024L * 1024L,
        maxRequestSize = 8L * 1024L * 1024L
)
@WebServlet(name = "LicensePlateOcrController", urlPatterns = { "/api/v1/ocr/license-plate" })
public class LicensePlateOcrController extends HttpServlet {

    private static final String OCR_ROOT = "/ocr-license-plates";
    private static final long MAX_IMAGE_BYTES = 6L * 1024L * 1024L;

    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());
    private final AuditlogJpaController auditLogDAO = JpaFactory.getAuditlogController();
    private final LicensePlateOcrService ocrService = new LicensePlateOcrService();
    private final OcrPersistenceService ocrPersistence = new OcrPersistenceService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);

        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        Part image = imagePart(request);
        if (image == null || image.getSize() <= 0) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "NO_IMAGE",
                    "Upload a vehicle image using the image, upload, or file field.");
            return;
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "IMAGE_TOO_LARGE",
                    "The OCR image must be 6 MB or smaller.");
            return;
        }

        int ticketId = parsePositiveInt(request.getParameter("ticketId"));
        String action = normalizeAction(request.getParameter("action"));
        String expectedPlate = trim(request.getParameter("expectedPlate"));
        Integer bookingId = null;

        try {
            TicketContext ticket = ticketId > 0 ? ocrPersistence.loadTicketContext(ticketId) : null;
            if (ticketId > 0 && ticket == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_TICKET",
                        "The supplied ticketId does not exist.");
                return;
            }
            if (ticket != null) {
                bookingId = ticket.bookingId;
                if (expectedPlate == null || expectedPlate.isEmpty()) {
                    expectedPlate = ticket.expectedPlate;
                }
            }

            File savedImage = saveUploadedImage(image, ticketId, action);
            String imagePath = relativePath(savedImage);
            OcrResult ocr = ocrService.recognize(savedImage);
            String matchResult = matchResult(expectedPlate, ocr);
            int logId = ocrPersistence.insertOcrLog(auth.staffId, ticketId, bookingId, action, expectedPlate,
                    ocr, matchResult, imagePath);

            auditLogDAO.record(auth.staffId, "LICENSE_PLATE_OCR", ticketId > 0 ? "Ticket" : "OCR",
                    ticketId > 0 ? String.valueOf(ticketId) : String.valueOf(logId),
                    "match_result=" + matchResult + "; detected_plate=" + safe(ocr.getPlate()));

            response.getWriter().write(resultJson(logId, ticketId, bookingId, action, expectedPlate,
                    ocr, matchResult, imagePath));
        } catch (Exception ex) {
            log("License plate OCR failed", ex);
            response.getWriter().write(unavailableJson(ticketId, action, expectedPlate, ex.getMessage()));
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, staffDao,
                "manager", "staff", "parking_staff", "attendant");
        if (token == null) {
            return null;
        }
        try {
            return new AuthContext(Integer.parseInt(staffDao.getStaffIdByToken(token)));
        } catch (Exception ex) {
            throw new IOException("Authenticated staff id is invalid", ex);
        }
    }

    private Part imagePart(HttpServletRequest request) throws IOException, ServletException {
        Part part = request.getPart("image");
        if (part == null) part = request.getPart("upload");
        if (part == null) part = request.getPart("file");
        return part;
    }

    private File saveUploadedImage(Part image, int ticketId, String action) throws IOException {
        File folder = new File(ocrRoot(), new SimpleDateFormat("yyyyMMdd").format(new Date()));
        ensureDirectory(folder);
        String extension = extension(image.getSubmittedFileName(), image.getContentType());
        String fileName = "ocr-"
                + (ticketId > 0 ? "ticket-" + ticketId + "-" : "")
                + action.toLowerCase() + "-"
                + System.currentTimeMillis() + extension;
        File target = new File(folder, fileName);
        image.write(target.getAbsolutePath());
        return target;
    }

    private String ocrRoot() {
        String configured = SmartParkingConfig.value("OCR_IMAGE_DIR");
        return configured.isEmpty()
                ? SmartParkingConfig.tomcatDataDir("ocr-license-plates").getAbsolutePath()
                : configured;
    }

    private void ensureDirectory(File dir) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create OCR directory.");
        }
        if (!dir.isDirectory()) {
            throw new IOException("OCR path is not a directory.");
        }
    }

    private String relativePath(File file) {
        File root = new File(ocrRoot());
        String rootPath = root.getAbsolutePath();
        String filePath = file.getAbsolutePath();
        if (filePath.startsWith(rootPath)) {
            return OCR_ROOT + filePath.substring(rootPath.length()).replace(File.separatorChar, '/');
        }
        return filePath;
    }

    private String extension(String submittedName, String contentType) {
        String name = submittedName == null ? "" : submittedName.toLowerCase();
        if (name.endsWith(".png")) return ".png";
        if (name.endsWith(".webp")) return ".webp";
        if (contentType != null && contentType.toLowerCase().contains("png")) return ".png";
        if (contentType != null && contentType.toLowerCase().contains("webp")) return ".webp";
        return ".jpg";
    }

    private String matchResult(String expectedPlate, OcrResult ocr) {
        if ("OCR_UNAVAILABLE".equals(ocr.getStatus()) || "OCR_ERROR".equals(ocr.getStatus())) {
            return "OCR_UNAVAILABLE";
        }
        if (ocr.getPlate() == null || ocr.getPlate().trim().isEmpty()) {
            return "UNREADABLE";
        }
        if (expectedPlate == null || expectedPlate.trim().isEmpty()) {
            return "NOT_COMPARED";
        }
        return ParkingExceptionPolicy.plateMatches(expectedPlate, ocr.getPlate()) ? "MATCH" : "MISMATCH";
    }

    private String resultJson(int logId, int ticketId, Integer bookingId, String action, String expectedPlate,
            OcrResult ocr, String matchResult, String imagePath) {
        return "{\"success\":true,"
                + "\"ocrLogId\":" + logId + ","
                + "\"ticketId\":" + (ticketId > 0 ? String.valueOf(ticketId) : "null") + ","
                + "\"bookingId\":" + (bookingId != null && bookingId.intValue() > 0 ? String.valueOf(bookingId) : "null") + ","
                + "\"action\":\"" + escapeJson(action) + "\","
                + "\"ocrStatus\":\"" + escapeJson(ocr.getStatus()) + "\","
                + "\"matchResult\":\"" + escapeJson(matchResult) + "\","
                + "\"message\":\"" + escapeJson(messageFor(matchResult)) + "\","
                + "\"expectedPlate\":\"" + escapeJson(expectedPlate) + "\","
                + "\"detectedPlate\":\"" + escapeJson(ocr.getPlate()) + "\","
                + "\"confidence\":" + (ocr.getConfidence() == null ? "null" : ocr.getConfidence()) + ","
                + "\"imagePath\":\"" + escapeJson(imagePath) + "\"}";
    }

    private String unavailableJson(int ticketId, String action, String expectedPlate, String message) {
        return "{\"success\":true,"
                + "\"ticketId\":" + (ticketId > 0 ? String.valueOf(ticketId) : "null") + ","
                + "\"action\":\"" + escapeJson(action) + "\","
                + "\"ocrStatus\":\"OCR_UNAVAILABLE\","
                + "\"matchResult\":\"OCR_UNAVAILABLE\","
                + "\"message\":\"" + escapeJson(message == null || message.trim().isEmpty()
                    ? "OCR is unavailable. Staff can continue with QR verification."
                    : message) + "\","
                + "\"expectedPlate\":\"" + escapeJson(expectedPlate) + "\","
                + "\"detectedPlate\":\"\","
                + "\"confidence\":null}";
    }

    private String messageFor(String matchResult) {
        if ("MATCH".equals(matchResult)) return "Khớp biển số";
        if ("MISMATCH".equals(matchResult)) return "Không khớp biển số";
        if ("UNREADABLE".equals(matchResult)) return "Không đọc được biển số";
        if ("OCR_UNAVAILABLE".equals(matchResult)) return "OCR_UNAVAILABLE";
        return "Đã đọc biển số, chưa có biển số chuẩn để so sánh";
    }

    private String normalizeAction(String action) {
        if (action == null) {
            return "UNKNOWN";
        }
        String value = action.trim().toUpperCase();
        return ("CHECK_IN".equals(value) || "CHECK_OUT".equals(value)) ? value : "UNKNOWN";
    }

    private int parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value.trim());
            return parsed > 0 ? parsed : 0;
        } catch (Exception ex) {
            return 0;
        }
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"error\":\"" + escapeJson(code)
                + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String safe(String value) {
        return value == null ? "" : value;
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

    private static final class AuthContext {
        private final int staffId;

        private AuthContext(int staffId) {
            this.staffId = staffId;
        }
    }
}
