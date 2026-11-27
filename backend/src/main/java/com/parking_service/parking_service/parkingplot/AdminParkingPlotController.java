package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import com.parking_service.parking_service.parkingplot.dto.AdminPlotSummary;
import com.parking_service.parking_service.parkingplot.dto.ModerationRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative parking plot oversight and moderation endpoints ({@code /api/v1/admin/parking-plots/**}).
 */
@RestController
@RequestMapping("/api/v1/admin/parking-plots")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminParkingPlotController {

    private final ParkingPlotService parkingPlotService;

    @GetMapping
    public Map<String, Object> listPlots(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "ownerAccountId", required = false) Integer ownerAccountId,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") int size) {
        return parkingPlotService.listAdminPlots(status, city, ownerAccountId, q, page, size);
    }

    @PatchMapping("/{plotId}/moderate")
    public Map<String, Object> moderatePlot(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw,
            @FlexiblePayload ModerationRequest payload) {
        int plotId = parseId(plotIdRaw);
        AdminPlotSummary updated = parkingPlotService.moderatePlot(
                principal.accountId(),
                plotId,
                payload != null ? payload.action() : null,
                payload != null ? payload.moderationNote() : null);
        return ApiResponses.ok("plot", updated);
    }

    private int parseId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_ID", "Invalid plot ID.");
        }
    }
}
