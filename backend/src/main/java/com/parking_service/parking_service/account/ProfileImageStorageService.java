package com.parking_service.parking_service.account;

import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.storage.ImageUploadSupport;
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import java.nio.file.Path;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Persists account profile pictures into {@code storage/profile_image/{accountId}_{uuid}.{ext}}
 * governed by {@code PROFILE_IMAGE_*} keys in {@code system_config}.
 */
@Service
@RequiredArgsConstructor
public class ProfileImageStorageService {

    private static final String URL_PREFIX = "/storage/profile_image/";

    private final AppProperties appProperties;
    private final SystemConfigService systemConfigService;

    public String storeProfilePicture(Integer accountId, String previousUrl, MultipartFile file) {
        long maxMb = Math.min(50L, systemConfigService.getLongValue("PROFILE_IMAGE_MAX_SIZE_MB", 5L, 1L));
        Set<String> allowed = ImageUploadSupport.parseAllowedExtensions(
                systemConfigService.getValue("PROFILE_IMAGE_ALLOWED_TYPES"),
                ".jpg,.jpeg,.png,.webp");

        Path rootDir = Path.of(appProperties.getStorage().getProfileImageDir());
        ImageUploadSupport.StoredImage stored = ImageUploadSupport.storeImage(
                file,
                rootDir,
                accountId + "_",
                allowed,
                maxMb);

        ImageUploadSupport.deleteIfInsideRoot(rootDir, previousUrl, URL_PREFIX);
        return URL_PREFIX + stored.uniqueFileName();
    }
}
