package com.parking_service.parking_service.parkingplot.fee;

import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.parkingplot.ParkingPlot;
import com.parking_service.parking_service.parkingplot.ParkingPlotRepository;
import com.parking_service.parking_service.parkingplot.ParkingPlotVehicleFee;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationRequest;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads a published parking plot and delegates session fee estimation to {@link ParkingFeeCalculatorEngine}.
 */
@Service
@RequiredArgsConstructor
public class ParkingFeeCalculationService {

    private final ParkingPlotRepository parkingPlotRepository;
    private final ParkingFeeCalculatorEngine engine;

    @Transactional(readOnly = true)
    public FeeCalculationResponse calculateForPublishedPlot(Integer plotId, FeeCalculationRequest request) {
        if (plotId == null || plotId <= 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_ID", "Invalid plot ID.");
        }
        if (request == null || request.vehicleTypeId() == null || request.vehicleTypeId() <= 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "A valid vehicleTypeId is required.");
        }

        ParkingPlot plot = parkingPlotRepository.findWithOwnerByPlotId(plotId)
                .filter(p -> "PUBLISHED".equalsIgnoreCase(p.getStatus())
                        && p.getOwner() != null
                        && p.getOwner().getAccountType() == AccountType.PARKING_OWNER
                        && "ACTIVE".equalsIgnoreCase(p.getOwner().getStatus())
                        && p.getOwner().isProfileCompleted())
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "PLOT_NOT_FOUND",
                        "Published parking plot not found."));

        ParkingPlotVehicleFee rule = plot.getVehicleFees().stream()
                .filter(f -> f.isActive()
                        && f.getVehicleType() != null
                        && request.vehicleTypeId().equals(f.getVehicleType().getVehicleTypeId()))
                .findFirst()
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "VEHICLE_FEE_NOT_FOUND",
                        "This parking plot does not have an active fee schedule for the selected vehicle type."));

        return engine.calculate(
                plot.getPlotId(),
                rule,
                request.checkInTime(),
                request.checkOutTime(),
                request.durationMinutes());
    }
}
