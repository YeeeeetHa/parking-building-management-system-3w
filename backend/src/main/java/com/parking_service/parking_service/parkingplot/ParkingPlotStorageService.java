package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.storage.ImageUploadSupport;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Persists parking plot photos under {@code storage/parking_image/{plotId}/{uuid}.{ext}}
 * governed by {@code PARKING_IMAGE_*} keys in {@code system_config}.
 */
@Service
@RequiredArgsConstructor
public class ParkingPlotStorageService {

    private static final String URL_PREFIX = "/storage/parking_image/";

    private final AppProperties appProperties;
    private final SystemConfigService systemConfigService;
    private final ParkingPlotPhotoRepository photoRepository;

    @Transactional
    public List<ParkingPlotPhoto> storePlotPhotos(ParkingPlot plot, List<MultipartFile> files) {
        List<MultipartFile> nonEmpty = files == null
                ? List.of()
                : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (nonEmpty.isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "At least one photo file is required.");
        }

        int maxCount = Math.min(20, systemConfigService.getIntValue("PARKING_IMAGE_MAX_COUNT", 5, 1));
        long existingCount = photoRepository.countByPlotPlotId(plot.getPlotId());
        if (existingCount + nonEmpty.size() > maxCount) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "MAX_PHOTOS_EXCEEDED",
                    "Each parking plot may have at most " + maxCount + " photos.");
        }

        long maxMb = Math.min(50L, systemConfigService.getLongValue("PARKING_IMAGE_MAX_SIZE_MB", 5L, 1L));
        Set<String> allowed = ImageUploadSupport.parseAllowedExtensions(
                systemConfigService.getValue("PARKING_IMAGE_ALLOWED_TYPES"),
                ".jpg,.jpeg,.png,.webp");

        Path rootDir = Path.of(appProperties.getStorage().getParkingImageDir());
        Path plotDir = rootDir.toAbsolutePath().normalize().resolve(String.valueOf(plot.getPlotId()));

        List<ParkingPlotPhoto> saved = new ArrayList<>();
        int nextSort = (int) existingCount;
        boolean hasCover = photoRepository.findByPlotPlotIdOrderBySortOrderAscPhotoIdAsc(plot.getPlotId())
                .stream()
                .anyMatch(ParkingPlotPhoto::isCover);

        for (MultipartFile file : nonEmpty) {
            ImageUploadSupport.StoredImage stored = ImageUploadSupport.storeImage(
                    file, plotDir, "", allowed, maxMb);
            ParkingPlotPhoto photo = ParkingPlotPhoto.builder()
                    .plot(plot)
                    .fileName(stored.fileName())
                    .filePath(URL_PREFIX + plot.getPlotId() + "/" + stored.uniqueFileName())
                    .fileType(stored.mimeType())
                    .fileSizeBytes(stored.sizeBytes())
                    .cover(!hasCover)
                    .sortOrder((short) nextSort++)
                    .uploadedAt(LocalDateTime.now())
                    .build();
            hasCover = true;
            saved.add(photoRepository.save(photo));
        }
        return saved;
    }

    @Transactional
    public void deletePhoto(ParkingPlot plot, Integer photoId) {
        ParkingPlotPhoto photo = photoRepository.findByPhotoIdAndPlotPlotId(photoId, plot.getPlotId())
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "PHOTO_NOT_FOUND",
                        "Photo not found."));

        Path rootDir = Path.of(appProperties.getStorage().getParkingImageDir());
        ImageUploadSupport.deleteIfInsideRoot(rootDir, photo.getFilePath(), URL_PREFIX);
        plot.getPhotos().remove(photo);
        photoRepository.delete(photo);
    }
}
