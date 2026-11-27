package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import com.parking_service.parking_service.parkingplot.dto.GeocodeResult;
import com.parking_service.parking_service.parkingplot.fee.ParkingFeeCalculationService;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationRequest;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only map discovery + fee calculator endpoints and authenticated Nominatim geocoding proxy.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ParkingMapController {

    private final ParkingPlotService parkingPlotService;
    private final ParkingFeeCalculationService feeCalculationService;
    private final GeocodingService geocodingService;

    @GetMapping("/public/health")
    public Map<String, Object> health() {
        return ApiResponses.ok("status", "UP");
    }

    @GetMapping("/public/vehicle-types")
    public Map<String, Object> listVehicleTypes() {
        return ApiResponses.ok("vehicleTypes", parkingPlotService.listActiveVehicleTypes());
    }

    @GetMapping("/public/parking-plots")
    public Map<String, Object> searchPublicPlots(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "vehicleTypeId", required = false) Short vehicleTypeId,
            @RequestParam(name = "maxBaseFee", required = false) BigDecimal maxBaseFee,
            @RequestParam(name = "open24h", required = false) Boolean open24h,
            @RequestParam(name = "amenities", required = false) String amenities,
            @RequestParam(name = "minLat", required = false) BigDecimal minLat,
            @RequestParam(name = "maxLat", required = false) BigDecimal maxLat,
            @RequestParam(name = "minLng", required = false) BigDecimal minLng,
            @RequestParam(name = "maxLng", required = false) BigDecimal maxLng,
            @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @RequestParam(name = "size", required = false, defaultValue = "50") int size) {
        return parkingPlotService.searchPublicPlots(
                q, city, vehicleTypeId, maxBaseFee, open24h, amenities,
                minLat, maxLat, minLng, maxLng, page, size);
    }

    @GetMapping("/public/parking-plots/{plotId}")
    public Map<String, Object> getPublicPlot(@PathVariable("plotId") String plotIdRaw) {
        int plotId = parsePlotId(plotIdRaw);
        return ApiResponses.ok("plot", parkingPlotService.getPublicPlotDetail(plotId));
    }

    @PostMapping("/public/parking-plots/{plotId}/calculate-fee")
    public Map<String, Object> calculateFee(
            @PathVariable("plotId") String plotIdRaw,
            @FlexiblePayload FeeCalculationRequest payload) {
        int plotId = parsePlotId(plotIdRaw);
        FeeCalculationResponse calc = feeCalculationService.calculateForPublishedPlot(plotId, payload);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", Boolean.TRUE);
        body.put("plotId", calc.plotId());
        body.put("vehicleTypeId", calc.vehicleTypeId());
        body.put("vehicleTypeName", calc.vehicleTypeName());
        body.put("pricingModel", calc.pricingModel());
        body.put("currency", calc.currency());
        body.put("durationMinutes", calc.durationMinutes());
        body.put("billableHours", calc.billableHours());
        body.put("billableDays", calc.billableDays());
        body.put("overnightNights", calc.overnightNights());
        body.put("dailyCapSavings", calc.dailyCapSavings());
        body.put("totalFee", calc.totalFee());
        body.put("monthlyFee", calc.monthlyFee());
        body.put("monthlyPassRecommended", calc.monthlyPassRecommended());
        body.put("breakdown", calc.breakdown());
        return body;
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @GetMapping("/geocode")
    public Map<String, Object> forwardGeocode(
            @RequestParam(name = "q", required = false) String q,
            HttpServletRequest request) {
        List<GeocodeResult> results = geocodingService.forwardGeocode(
                q, AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("results", results);
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')")
    @GetMapping("/geocode/reverse")
    public Map<String, Object> reverseGeocode(
            @RequestParam(name = "lat", required = false) BigDecimal lat,
            @RequestParam(name = "lng", required = false) BigDecimal lng,
            HttpServletRequest request) {
        GeocodeResult suggestion = geocodingService.reverseGeocode(
                lat, lng, AuthCookieSupport.resolveClientIp(request));
        return ApiResponses.ok("suggestion", suggestion);
    }

    private int parsePlotId(String raw) {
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
