package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.common.config.AppProperties;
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
        int maxCount = Math.min(20, systemConfigService.getIntValue("FEEDBACK_ATTACHMENT_MAX_COUNT", 5, 1));
        long maxMb = Math.min(100L, systemConfigService.getLongValue("FEEDBACK_ATTACHMENT_MAX_SIZE_MB", 10L, 1L));
        long maxSizeBytes = maxMb * 1024L * 1024L;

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

        int count = 0;
        for (MultipartFile file : files) {
            if (count >= maxCount) {
                break;
            }
            if (file == null || file.isEmpty()) {
                continue;
            }
            String originalName = file.getOriginalFilename();
            if (originalName == null || originalName.isBlank()) {
                continue;
            }
            String cleanOriginal = Path.of(originalName).getFileName().toString().trim();
            String mimeType = file.getContentType();
            if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/"))) {
                continue;
            }
            if (file.getSize() > maxSizeBytes) {
                continue;
            }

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
            count++;
        }
    }
}
