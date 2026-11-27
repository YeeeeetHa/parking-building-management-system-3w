package com.parking_service.parking_service.common.config;

import com.parking_service.parking_service.common.web.FlexiblePayloadArgumentResolver;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers {@link FlexiblePayloadArgumentResolver} and static serving for uploads and image storage.
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final FlexiblePayloadArgumentResolver flexiblePayloadArgumentResolver;
    private final AppProperties appProperties;

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(flexiblePayloadArgumentResolver);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registerDir(registry, "/uploads/**", appProperties.getStorage().getUploadDir());
        registerDir(registry, "/storage/profile_image/**", appProperties.getStorage().getProfileImageDir());
        registerDir(registry, "/storage/parking_image/**", appProperties.getStorage().getParkingImageDir());
    }

    private void registerDir(ResourceHandlerRegistry registry, String pattern, String dir) {
        Path path = Path.of(dir).toAbsolutePath().normalize();
        String location = path.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler(pattern).addResourceLocations(location);
    }
}
