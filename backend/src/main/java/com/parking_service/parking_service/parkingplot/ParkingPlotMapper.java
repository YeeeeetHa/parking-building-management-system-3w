package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.parkingplot.dto.AdminPlotSummary;
import com.parking_service.parking_service.parkingplot.dto.MapPlotSummary;
import com.parking_service.parking_service.parkingplot.dto.OwnerPlotDetail;
import com.parking_service.parking_service.parkingplot.dto.PhotoDto;
import com.parking_service.parking_service.parkingplot.dto.PlotDetail;
import com.parking_service.parking_service.parkingplot.dto.VehicleFeeDto;
import com.parking_service.parking_service.parkingplot.dto.VehicleTypeDto;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Projection mapper for vehicle types, map summaries, plot details, owner plots, and admin moderation rows.
 */
@Component
public class ParkingPlotMapper {

    public VehicleTypeDto toVehicleTypeDto(VehicleType vt) {
        return new VehicleTypeDto(
                vt.getVehicleTypeId(),
                ApiResponses.str(vt.getCode()),
                ApiResponses.str(vt.getDisplayName()),
                ApiResponses.str(vt.getIconName()),
                vt.getSortOrder());
    }

    public VehicleFeeDto toFeeDto(ParkingPlotVehicleFee fee) {
        VehicleType vt = fee.getVehicleType();
        return new VehicleFeeDto(
                fee.getPlotFeeId(),
                vt != null ? vt.getVehicleTypeId() : null,
                vt != null ? ApiResponses.str(vt.getCode()) : "",
                vt != null ? ApiResponses.str(vt.getDisplayName()) : "",
                vt != null ? ApiResponses.str(vt.getIconName()) : "",
                fee.getCapacity(),
                ApiResponses.str(fee.getPricingModel()),
                fee.getBaseFee(),
                fee.getExtraHourFee(),
                fee.getDailyMaxFee(),
                fee.getOvernightFee(),
                fee.getMonthlyFee(),
                ApiResponses.str(fee.getCurrency()),
                ApiResponses.str(fee.getFeeNote()),
                fee.isActive());
    }

    public PhotoDto toPhotoDto(ParkingPlotPhoto photo) {
        return new PhotoDto(
                photo.getPhotoId(),
                ApiResponses.str(photo.getFileName()),
                ApiResponses.str(photo.getFilePath()),
                ApiResponses.str(photo.getFileType()),
                photo.getFileSizeBytes(),
                photo.isCover(),
                photo.getSortOrder());
    }

    public MapPlotSummary toMapSummary(ParkingPlot plot, Short filterVehicleTypeId) {
        List<VehicleFeeDto> activeFees = activeFeeDtos(plot);
        VehicleFeeDto starting = activeFees.stream()
                .filter(f -> filterVehicleTypeId == null || filterVehicleTypeId.equals(f.vehicleTypeId()))
                .min(Comparator.comparing(VehicleFeeDto::baseFee, Comparator.nullsLast(BigDecimal::compareTo)))
                .orElse(activeFees.isEmpty() ? null : activeFees.get(0));

        String coverUrl = plot.getPhotos().stream()
                .sorted(Comparator.comparing(ParkingPlotPhoto::isCover).reversed()
                        .thenComparing(ParkingPlotPhoto::getSortOrder)
                        .thenComparing(ParkingPlotPhoto::getPhotoId))
                .map(ParkingPlotPhoto::getFilePath)
                .findFirst()
                .orElse(null);

        return new MapPlotSummary(
                plot.getPlotId(),
                ApiResponses.str(plot.getName()),
                ApiResponses.str(plot.getAddressLine()),
                ApiResponses.str(plot.getWardDistrict()),
                ApiResponses.str(plot.getCity()),
                plot.getLatitude(),
                plot.getLongitude(),
                plot.getTotalCapacity(),
                plot.isOpen24h(),
                ApiResponses.str(plot.getOperatingHours()),
                starting != null ? starting.baseFee() : null,
                starting != null ? starting.pricingModel() : null,
                coverUrl,
                amenityCodes(plot),
                activeFees);
    }

    public PlotDetail toPublicPlotDetail(ParkingPlot plot) {
        return new PlotDetail(
                plot.getPlotId(),
                ApiResponses.str(plot.getName()),
                ApiResponses.str(plot.getAddressLine()),
                ApiResponses.str(plot.getWardDistrict()),
                ApiResponses.str(plot.getCity()),
                plot.getLatitude(),
                plot.getLongitude(),
                plot.getTotalCapacity(),
                plot.isOpen24h(),
                ApiResponses.str(plot.getOperatingHours()),
                ApiResponses.str(plot.getContactPhone()),
                ApiResponses.str(plot.getAdditionalInfo()),
                plot.getOwner() != null ? ApiResponses.str(plot.getOwner().getBusinessName()) : "",
                plot.getOwner() != null ? ApiResponses.str(plot.getOwner().getSupportEmail()) : "",
                ApiResponses.str(plot.getStatus()),
                ApiResponses.fmtDirDate(plot.getPublishedAt()),
                amenityCodes(plot),
                activeFeeDtos(plot),
                photoDtos(plot));
    }

    public OwnerPlotDetail toOwnerPlotDetail(ParkingPlot plot) {
        return new OwnerPlotDetail(
                plot.getPlotId(),
                plot.getOwner() != null ? plot.getOwner().getAccountId() : null,
                ApiResponses.str(plot.getName()),
                ApiResponses.str(plot.getAddressLine()),
                ApiResponses.str(plot.getWardDistrict()),
                ApiResponses.str(plot.getCity()),
                plot.getLatitude(),
                plot.getLongitude(),
                plot.getTotalCapacity(),
                plot.isOpen24h(),
                ApiResponses.str(plot.getOperatingHours()),
                ApiResponses.str(plot.getContactPhone()),
                ApiResponses.str(plot.getAdditionalInfo()),
                ApiResponses.str(plot.getStatus()),
                ApiResponses.str(plot.getModerationNote()),
                ApiResponses.fmtDirDate(plot.getPublishedAt()),
                ApiResponses.fmtDirDate(plot.getCreatedAt()),
                ApiResponses.fmtDirDate(plot.getUpdatedAt()),
                amenityCodes(plot),
                plot.getVehicleFees().stream().map(this::toFeeDto).toList(),
                photoDtos(plot));
    }

    public AdminPlotSummary toAdminPlotSummary(ParkingPlot plot) {
        return new AdminPlotSummary(
                plot.getPlotId(),
                plot.getOwner() != null ? plot.getOwner().getAccountId() : null,
                plot.getOwner() != null ? ApiResponses.str(plot.getOwner().getName()) : "",
                plot.getOwner() != null ? ApiResponses.str(plot.getOwner().getEmail()) : "",
                plot.getOwner() != null ? ApiResponses.str(plot.getOwner().getBusinessName()) : "",
                plot.getOwner() != null ? ApiResponses.str(plot.getOwner().getStatus()) : "",
                ApiResponses.str(plot.getName()),
                ApiResponses.str(plot.getAddressLine()),
                ApiResponses.str(plot.getWardDistrict()),
                ApiResponses.str(plot.getCity()),
                plot.getLatitude(),
                plot.getLongitude(),
                plot.getTotalCapacity(),
                plot.isOpen24h(),
                ApiResponses.str(plot.getOperatingHours()),
                ApiResponses.str(plot.getStatus()),
                ApiResponses.str(plot.getModerationNote()),
                plot.getModeratedBy() != null ? ApiResponses.str(plot.getModeratedBy().getName()) : "",
                ApiResponses.fmtDirDate(plot.getPublishedAt()),
                ApiResponses.fmtDirDate(plot.getUpdatedAt()),
                amenityCodes(plot),
                plot.getVehicleFees().stream().map(this::toFeeDto).toList(),
                photoDtos(plot));
    }

    private List<String> amenityCodes(ParkingPlot plot) {
        return plot.getAmenities().stream()
                .map(ParkingPlotAmenity::getAmenityCode)
                .sorted()
                .toList();
    }

    private List<VehicleFeeDto> activeFeeDtos(ParkingPlot plot) {
        return plot.getVehicleFees().stream()
                .filter(ParkingPlotVehicleFee::isActive)
                .map(this::toFeeDto)
                .toList();
    }

    private List<PhotoDto> photoDtos(ParkingPlot plot) {
        return plot.getPhotos().stream()
                .sorted(Comparator.comparing(ParkingPlotPhoto::getSortOrder)
                        .thenComparing(ParkingPlotPhoto::getPhotoId))
                .map(this::toPhotoDto)
                .toList();
    }
}
