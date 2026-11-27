package com.parking_service.parking_service.common.storage;

import com.parking_service.parking_service.common.web.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

/**
 * Shared raster-image upload validation (extension, magic bytes, size limit, and path-traversal guard).
 */
public final class ImageUploadSupport {

    public static final Set<String> SAFE_RASTER_EXTENSIONS =
            Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp");

    private ImageUploadSupport() {
    }

    public static Set<String> parseAllowedExtensions(String csv, String fallbackCsv) {
        String source = (csv == null || csv.trim().isEmpty()) ? fallbackCsv : csv;
        Set<String> result = new LinkedHashSet<>();
        for (String token : source.split(",")) {
            String ext = token.trim().toLowerCase(Locale.ROOT);
            if (!ext.isEmpty()) {
                if (!ext.startsWith(".")) {
                    ext = "." + ext;
                }
                if (SAFE_RASTER_EXTENSIONS.contains(ext)) {
                    result.add(ext);
                }
            }
        }
        if (result.isEmpty()) {
            result.addAll(Set.of(".jpg", ".jpeg", ".png", ".webp"));
        }
        return result;
    }

    public static String normalizeAndValidateConfigExtensions(String csv) {
        if (csv == null || csv.trim().isEmpty() || csv.trim().length() > 255) {
            return null;
        }
        Set<String> parsed = new LinkedHashSet<>();
        for (String raw : csv.split(",")) {
            String ext = raw.trim().toLowerCase(Locale.ROOT);
            if (ext.isEmpty()) {
                continue;
            }
            if (!ext.startsWith(".") || !SAFE_RASTER_EXTENSIONS.contains(ext)) {
                return null;
            }
            parsed.add(ext);
        }
        return parsed.isEmpty() ? null : String.join(",", parsed);
    }

    public record StoredImage(String fileName, String uniqueFileName, String mimeType, int sizeBytes, Path path) {
    }

    public static StoredImage storeImage(
            MultipartFile file,
            Path targetDir,
            String fileNamePrefix,
            Set<String> allowedExtensions,
            long maxSizeMb) {
        if (file == null || file.isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Image file is required.");
        }
        long maxBytes = Math.max(1L, maxSizeMb) * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw ApiException.withErrorKey(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "FILE_TOO_LARGE",
                    "Image file exceeds the maximum allowed size of " + maxSizeMb + " MB.");
        }

        String originalName = file.getOriginalFilename();
        String cleanOriginal = originalName == null ? "image" : Path.of(originalName).getFileName().toString().trim();
        if (cleanOriginal.isEmpty()) {
            cleanOriginal = "image";
        }
        String ext = extractExtension(cleanOriginal);
        if (!allowedExtensions.contains(ext)) {
            throw ApiException.withErrorKey(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "UNSUPPORTED_IMAGE_TYPE",
                    "Unsupported image format. Allowed types: " + String.join(", ", allowedExtensions));
        }

        byte[] header = new byte[16];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        } catch (IOException ex) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Unable to read uploaded image.");
        }

        String detectedMime = detectRasterMime(header, read);
        if (detectedMime == null || !matchesExtensionAndMime(ext, detectedMime, file.getContentType())) {
            throw ApiException.withErrorKey(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "UNSUPPORTED_IMAGE_TYPE",
                    "File contents do not match a supported raster image format.");
        }

        Path root = targetDir.toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to prepare image storage directory.", ex);
        }

        String uniqueName = (fileNamePrefix == null ? "" : fileNamePrefix) + UUID.randomUUID() + ext;
        Path dest = root.resolve(uniqueName).normalize();
        if (!dest.startsWith(root)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid file path.");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to persist uploaded image.", ex);
        }

        return new StoredImage(
                cleanOriginal,
                uniqueName,
                detectedMime,
                (int) Math.min(Integer.MAX_VALUE, Math.max(1L, file.getSize())),
                dest);
    }

    public static void deleteIfInsideRoot(Path rootDir, String publicUrl, String urlPrefix) {
        if (publicUrl == null || publicUrl.isBlank() || !publicUrl.startsWith(urlPrefix)) {
            return;
        }
        String rel = publicUrl.substring(urlPrefix.length()).replaceFirst("^/+", "");
        if (rel.isEmpty()) {
            return;
        }
        Path root = rootDir.toAbsolutePath().normalize();
        Path target = root.resolve(rel).normalize();
        if (target.startsWith(root)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
            }
        }
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot).toLowerCase(Locale.ROOT) : "";
    }

    private static String detectRasterMime(byte[] b, int len) {
        if (len >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (len >= 8
                && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "image/png";
        }
        if (len >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        if (len >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                && (b[4] == '7' || b[4] == '9') && b[5] == 'a') {
            return "image/gif";
        }
        if (len >= 2 && b[0] == 'B' && b[1] == 'M') {
            return "image/bmp";
        }
        return null;
    }

    private static boolean matchesExtensionAndMime(String ext, String detectedMime, String declaredContentType) {
        if (declaredContentType != null && !declaredContentType.isBlank()) {
            String lowerCt = declaredContentType.toLowerCase(Locale.ROOT);
            if (lowerCt.contains("svg") || !lowerCt.startsWith("image/")) {
                return false;
            }
        }
        return switch (ext) {
            case ".jpg", ".jpeg" -> "image/jpeg".equals(detectedMime);
            case ".png" -> "image/png".equals(detectedMime);
            case ".webp" -> "image/webp".equals(detectedMime);
            case ".gif" -> "image/gif".equals(detectedMime);
            case ".bmp" -> "image/bmp".equals(detectedMime);
            default -> false;
        };
    }
}
