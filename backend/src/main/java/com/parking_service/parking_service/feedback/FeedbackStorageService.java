package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Persists uploaded feedback attachments under {@code ${app.storage.upload-dir}/feedback/{caseId}/}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackStorageService {

    private static final String UPLOAD_URL_PREFIX = "/uploads/feedback";

    private final AppProperties appProperties;
    private final SystemConfigService systemConfigService;
    private final CaseAttachmentRepository attachmentRepository;

    public void saveAttachments(SupportCase supportCase, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return;
        }
        List<MultipartFile> nonEmpty = files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .toList();
        if (nonEmpty.isEmpty()) {
            return;
        }
        int maxCount = Math.min(20, systemConfigService.getIntValue("FEEDBACK_ATTACHMENT_MAX_COUNT", 5, 1));
        if (nonEmpty.size() > maxCount) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "MAX_ATTACHMENTS_EXCEEDED",
                    "You can upload at most " + maxCount + " attachments.");
        }
        long maxMb = Math.min(100L, systemConfigService.getLongValue("FEEDBACK_ATTACHMENT_MAX_SIZE_MB", 10L, 1L));
        long maxSizeBytes = maxMb * 1024L * 1024L;

        for (MultipartFile file : nonEmpty) {
            String mimeType = file.getContentType();
            if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/"))
                    || mimeType.contains("svg")) {
                throw ApiException.withErrorKey(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE",
                        "Only image or video attachments are supported.");
            }
            if (file.getSize() > maxSizeBytes) {
                throw ApiException.withErrorKey(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE",
                        "Attachment exceeds maximum allowed size of " + maxMb + " MB.");
            }
        }

        Path rootDir = Path.of(appProperties.getStorage().getUploadDir())
                .toAbsolutePath()
                .normalize()
                .resolve("feedback")
                .resolve(String.valueOf(supportCase.getCaseId()));

        try {
            Files.createDirectories(rootDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to prepare upload directory.", ex);
        }

        for (MultipartFile file : nonEmpty) {
            String originalName = file.getOriginalFilename();
            String cleanOriginal = (originalName == null || originalName.isBlank())
                    ? "attachment"
                    : Path.of(originalName).getFileName().toString().trim();
            String mimeType = file.getContentType();

            String ext = "";
            int dotIdx = cleanOriginal.lastIndexOf('.');
            if (dotIdx >= 0) {
                ext = cleanOriginal.substring(dotIdx);
            }
            String uniqueName = UUID.randomUUID() + ext;
            Path dest = rootDir.resolve(uniqueName).normalize();
            if (!dest.startsWith(rootDir)) {
                continue;
            }

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                log.error("Failed to store feedback attachment {}", cleanOriginal, ex);
                continue;
            }

            CaseAttachment entity = CaseAttachment.builder()
                    .supportCase(supportCase)
                    .fileName(cleanOriginal)
                    .filePath(UPLOAD_URL_PREFIX + "/" + supportCase.getCaseId() + "/" + uniqueName)
                    .fileType(mimeType)
                    .fileSizeBytes((int) Math.min(Integer.MAX_VALUE, file.getSize()))
                    .uploadedAt(LocalDateTime.now())
                    .build();
            attachmentRepository.save(entity);
        }
    }
}
