package service;

import utils.SmartParkingConfig;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/**
 * OCR adapter for license plate recognition.
 *
 * The controller depends on this service instead of a vendor directly so the
 * provider can be replaced later without changing the QR scan flow.
 */
public class LicensePlateOcrService {

    private static final String DEFAULT_API_URL = "https://api.platerecognizer.com/v1/plate-reader/";
    private static final int TIMEOUT_MS = 12000;
    private static final double DEFAULT_MIN_CONFIDENCE = 0.30d;

    public OcrResult recognize(File imageFile) {
        String apiKey = config("OCR_API_KEY");
        if (apiKey.isEmpty()) {
            return OcrResult.unavailable("OCR_API_KEY is not configured.");
        }
        if (imageFile == null || !imageFile.isFile()) {
            return OcrResult.error("OCR image file is missing.");
        }

        try {
            OcrResult result = recognizeSingle(imageFile, apiKey);
            if (isUsablePlate(result)) {
                return result;
            }

            OcrResult bestResult = result;
            for (int degrees : new int[] {90, 270, 180}) {
                File rotated = rotatedImage(imageFile, degrees);
                if (rotated == null) {
                    continue;
                }
                try {
                    OcrResult rotatedResult = recognizeSingle(rotated, apiKey);
                    if (isUsablePlate(rotatedResult)) {
                        return rotatedResult;
                    }
                    bestResult = betterResult(bestResult, rotatedResult);
                } finally {
                    rotated.delete();
                }
            }
            return "SUCCESS".equals(bestResult.getStatus())
                    ? OcrResult.unreadable(bestResult.getRawResponse())
                    : bestResult;
        } catch (Exception ex) {
            return OcrResult.unavailable(ex.getMessage());
        }
    }

    private boolean isUsablePlate(OcrResult result) {
        return "SUCCESS".equals(result.getStatus())
                && result.getPlate() != null
                && !result.getPlate().trim().isEmpty()
                && (result.getConfidence() == null || result.getConfidence().doubleValue() >= minConfidence());
    }

    private OcrResult betterResult(OcrResult left, OcrResult right) {
        if (left == null) return right;
        if (right == null) return left;
        if (!"SUCCESS".equals(left.getStatus()) && "SUCCESS".equals(right.getStatus())) return right;
        if ("SUCCESS".equals(left.getStatus()) && "SUCCESS".equals(right.getStatus())) {
            double leftScore = left.getConfidence() == null ? 0d : left.getConfidence().doubleValue();
            double rightScore = right.getConfidence() == null ? 0d : right.getConfidence().doubleValue();
            return rightScore > leftScore ? right : left;
        }
        return "NO_PLATE".equals(left.getStatus()) ? right : left;
    }

    private double minConfidence() {
        try {
            String configured = config("OCR_MIN_CONFIDENCE");
            return configured.isEmpty() ? DEFAULT_MIN_CONFIDENCE : Double.parseDouble(configured);
        } catch (Exception ex) {
            return DEFAULT_MIN_CONFIDENCE;
        }
    }

    private OcrResult recognizeSingle(File imageFile, String apiKey) throws Exception {
        HttpURLConnection connection = null;
        try {
            String boundary = "----SmartParkingOcr" + System.currentTimeMillis();
            URL url = new URL(config("OCR_API_URL").isEmpty() ? DEFAULT_API_URL : config("OCR_API_URL"));
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Token " + apiKey);
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            try (OutputStream out = connection.getOutputStream()) {
                writeFilePart(out, boundary, imageFile);
                writeRegions(out, boundary, config("OCR_REGIONS"));
                out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            }

            int status = connection.getResponseCode();
            String body = readBody(status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                return OcrResult.unavailable("OCR provider returned HTTP " + status, body);
            }

            String firstResult = firstResultsObject(body);
            if (firstResult == null) {
                return OcrResult.unreadable(body);
            }

            String plate = extractJsonString(firstResult, "plate");
            Double score = extractJsonNumber(firstResult, "score");
            if (plate == null || plate.trim().isEmpty()) {
                return OcrResult.unreadable(body);
            }

            return OcrResult.success(plate.trim().toUpperCase(), score, body);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private File rotatedImage(File imageFile, int degrees) {
        try {
            BufferedImage source = ImageIO.read(imageFile);
            if (source == null) {
                return null;
            }
            int normalized = ((degrees % 360) + 360) % 360;
            int width = source.getWidth();
            int height = source.getHeight();
            int targetWidth = normalized == 90 || normalized == 270 ? height : width;
            int targetHeight = normalized == 90 || normalized == 270 ? width : height;
            BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = target.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.translate(targetWidth / 2.0, targetHeight / 2.0);
                graphics.rotate(Math.toRadians(normalized));
                graphics.translate(-width / 2.0, -height / 2.0);
                graphics.drawImage(source, 0, 0, null);
            } finally {
                graphics.dispose();
            }
            File rotated = File.createTempFile("smartparking-ocr-rotated-" + normalized + "-", ".jpg");
            ImageIO.write(target, "jpg", rotated);
            return rotated;
        } catch (Exception ex) {
            return null;
        }
    }

    private void writeFilePart(OutputStream out, String boundary, File imageFile) throws IOException {
        String header = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"upload\"; filename=\"" + imageFile.getName() + "\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.UTF_8));
        try (FileInputStream in = new FileInputStream(imageFile)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private void writeRegions(OutputStream out, String boundary, String regions) throws IOException {
        if (regions == null || regions.trim().isEmpty()) {
            return;
        }
        String[] values = regions.split(",");
        for (String value : values) {
            String region = value.trim();
            if (region.isEmpty()) {
                continue;
            }
            String part = "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"regions\"\r\n\r\n"
                    + region + "\r\n";
            out.write(part.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String readBody(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        return new String(output.toByteArray(), StandardCharsets.UTF_8);
    }

    private String firstResultsObject(String json) {
        if (json == null) {
            return null;
        }
        int resultsIdx = json.indexOf("\"results\"");
        int arrayStart = resultsIdx < 0 ? -1 : json.indexOf('[', resultsIdx);
        int objectStart = arrayStart < 0 ? -1 : json.indexOf('{', arrayStart);
        if (objectStart < 0) {
            return null;
        }

        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = objectStart; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (ch == '"' && !escaped) {
                inString = !inString;
            }
            if (!inString) {
                if (ch == '{') depth++;
                if (ch == '}') {
                    depth--;
                    if (depth == 0) {
                        return json.substring(objectStart, i + 1);
                    }
                }
            }
            escaped = ch == '\\' && !escaped;
            if (ch != '\\') {
                escaped = false;
            }
        }
        return null;
    }

    private String extractJsonString(String json, String key) {
        String marker = "\"" + key + "\"";
        int keyIdx = json.indexOf(marker);
        int colonIdx = keyIdx < 0 ? -1 : json.indexOf(':', keyIdx + marker.length());
        int start = colonIdx < 0 ? -1 : json.indexOf('"', colonIdx);
        if (start < 0) {
            return null;
        }
        boolean escaped = false;
        for (int i = start + 1; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (ch == '"' && !escaped) {
                return json.substring(start + 1, i).replace("\\\"", "\"");
            }
            escaped = ch == '\\' && !escaped;
            if (ch != '\\') {
                escaped = false;
            }
        }
        return null;
    }

    private Double extractJsonNumber(String json, String key) {
        String marker = "\"" + key + "\"";
        int keyIdx = json.indexOf(marker);
        int colonIdx = keyIdx < 0 ? -1 : json.indexOf(':', keyIdx + marker.length());
        if (colonIdx < 0) {
            return null;
        }
        int start = colonIdx + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        int end = start;
        while (end < json.length() && "-0123456789.".indexOf(json.charAt(end)) >= 0) end++;
        try {
            return Double.valueOf(json.substring(start, end));
        } catch (Exception ex) {
            return null;
        }
    }

    private String config(String key) {
        return SmartParkingConfig.value(key);
    }

    public static final class OcrResult {
        private final String status;
        private final String plate;
        private final Double confidence;
        private final String rawResponse;
        private final String errorMessage;

        private OcrResult(String status, String plate, Double confidence, String rawResponse, String errorMessage) {
            this.status = status;
            this.plate = plate;
            this.confidence = confidence;
            this.rawResponse = rawResponse;
            this.errorMessage = errorMessage;
        }

        public static OcrResult success(String plate, Double confidence, String rawResponse) {
            return new OcrResult("SUCCESS", plate, confidence, rawResponse, null);
        }

        public static OcrResult unreadable(String rawResponse) {
            return new OcrResult("NO_PLATE", null, null, rawResponse, null);
        }

        public static OcrResult unavailable(String message) {
            return unavailable(message, null);
        }

        public static OcrResult unavailable(String message, String rawResponse) {
            return new OcrResult("OCR_UNAVAILABLE", null, null, rawResponse, message);
        }

        public static OcrResult error(String message) {
            return new OcrResult("OCR_ERROR", null, null, null, message);
        }

        public String getStatus() { return status; }
        public String getPlate() { return plate; }
        public Double getConfidence() { return confidence; }
        public String getRawResponse() { return rawResponse; }
        public String getErrorMessage() { return errorMessage; }
    }
}
