package com.parking_service.parking_service.blacklist;

import com.parking_service.parking_service.common.web.FlexiblePayload;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only blacklist check endpoint ({@code POST /api/v1/public/blacklist-check}).
 */
@RestController
@RequestMapping("/api/v1/public/blacklist-check")
@RequiredArgsConstructor
public class PublicBlacklistController {

    private final BlacklistService blacklistService;

    @PostMapping
    public Map<String, Object> check(
            @FlexiblePayload CheckRequest payload,
            HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return blacklistService.publicCheck(payload.email(), payload.licensePlate());
    }

    public record CheckRequest(String email, String licensePlate) {
    }
}
