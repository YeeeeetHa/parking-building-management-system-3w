package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import com.parking_service.parking_service.parkingplot.dto.CreateParkingPlotRequest;
import com.parking_service.parking_service.parkingplot.dto.OwnerPlotDetail;
import com.parking_service.parking_service.parkingplot.dto.PhotoDto;
import com.parking_service.parking_service.parkingplot.dto.StatusPatchRequest;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Parking owner CRUD, photo upload, and lifecycle endpoints ({@code /api/v1/owner/parking-plots/**}).
 */
@RestController
@RequestMapping("/api/v1/owner/parking-plots")
@PreAuthorize("hasRole('PARKING_OWNER')")
@RequiredArgsConstructor
public class OwnerParkingPlotController {

    private final ParkingPlotService parkingPlotService;

    @GetMapping
    public Map<String, Object> listPlots(
            @AuthenticationPrincipal AccountPrincipal principal,
            @RequestParam(name = "status", required = false) String status) {
        return parkingPlotService.listOwnerPlots(principal.accountId(), status);
    }

    @GetMapping("/{plotId}")
    public Map<String, Object> getPlot(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw) {
        int plotId = parseId(plotIdRaw);
        return ApiResponses.ok("plot", parkingPlotService.getOwnerPlot(principal.accountId(), plotId));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createPlot(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload CreateParkingPlotRequest payload) {
        OwnerPlotDetail created = parkingPlotService.createPlot(principal.accountId(), payload);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponses.ok("plot", created));
    }

    @PutMapping("/{plotId}")
    public Map<String, Object> updatePlot(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw,
            @FlexiblePayload CreateParkingPlotRequest payload) {
        int plotId = parseId(plotIdRaw);
        OwnerPlotDetail updated = parkingPlotService.updatePlot(principal.accountId(), plotId, payload);
        return ApiResponses.ok("plot", updated);
    }

    @PatchMapping("/{plotId}/status")
    public Map<String, Object> patchStatus(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw,
            @FlexiblePayload StatusPatchRequest payload) {
        int plotId = parseId(plotIdRaw);
        return parkingPlotService.patchOwnerPlotStatus(
                principal.accountId(), plotId, payload != null ? payload.status() : null);
    }

    @DeleteMapping("/{plotId}")
    public Map<String, Object> deletePlot(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw) {
        int plotId = parseId(plotIdRaw);
        return parkingPlotService.archiveOwnerPlot(principal.accountId(), plotId);
    }

    @PostMapping(value = "/{plotId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadPhotos(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw,
            @RequestPart(name = "photos", required = false) List<MultipartFile> photos,
            @RequestPart(name = "files", required = false) List<MultipartFile> files) {
        int plotId = parseId(plotIdRaw);
        List<MultipartFile> resolved = (photos != null && !photos.isEmpty()) ? photos : files;
        List<PhotoDto> saved = parkingPlotService.uploadPlotPhotos(principal.accountId(), plotId, resolved);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponses.ok("photos", saved));
    }

    @DeleteMapping("/{plotId}/photos/{photoId}")
    public Map<String, Object> deletePhoto(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("plotId") String plotIdRaw,
            @PathVariable("photoId") String photoIdRaw) {
        int plotId = parseId(plotIdRaw);
        int photoId = parseId(photoIdRaw);
        parkingPlotService.deletePlotPhoto(principal.accountId(), plotId, photoId);
        return ApiResponses.ok("message", "Photo deleted.");
    }

    private int parseId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_ID", "Invalid identifier.");
        }
    }
}
