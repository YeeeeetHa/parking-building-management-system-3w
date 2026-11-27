package com.parking_service.parking_service.parkingplot.fee;

import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.parkingplot.ParkingPlotVehicleFee;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationResponse;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeLineItem;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Pure stateless backend domain engine computing exact parking session fees across
 * {@code FREE}, {@code FLAT_PER_ENTRY}, {@code HOURLY}, and {@code DAILY} pricing models.
 */
@Component
public class ParkingFeeCalculatorEngine {

    private static final long MAX_DURATION_MINUTES = 365L * 24L * 60L; // 525,600 min

    public FeeCalculationResponse calculate(
            Integer plotId,
            ParkingPlotVehicleFee rule,
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            Long durationMinutes) {
        if (rule == null || rule.getVehicleType() == null) {
            throw ApiException.withErrorKey(HttpStatus.NOT_FOUND, "VEHICLE_FEE_NOT_FOUND",
                    "Vehicle fee schedule not found.");
        }

        long resolvedMinutes = resolveDurationMinutes(checkInTime, checkOutTime, durationMinutes);
        long billableHours = Math.max(1L, (resolvedMinutes + 59L) / 60L);
        long billableDays = Math.max(1L, (resolvedMinutes + 1439L) / 1440L);
        long overnightNights = countOvernightNights(checkInTime, checkOutTime, resolvedMinutes);

        String model = rule.getPricingModel() == null
                ? "HOURLY"
                : rule.getPricingModel().trim().toUpperCase(Locale.ROOT);
        String currency = rule.getCurrency() == null || rule.getCurrency().isBlank()
                ? "VND"
                : rule.getCurrency().trim().toUpperCase(Locale.ROOT);

        BigDecimal baseFee = nonNullZero(rule.getBaseFee());
        BigDecimal extraHourFee = rule.getExtraHourFee() != null ? rule.getExtraHourFee() : baseFee;
        BigDecimal dailyMaxFee = rule.getDailyMaxFee();
        BigDecimal overnightFee = rule.getOvernightFee();
        BigDecimal monthlyFee = rule.getMonthlyFee();

        List<FeeLineItem> breakdown = new ArrayList<>();
        BigDecimal totalFee = BigDecimal.ZERO;
        BigDecimal dailyCapSavings = BigDecimal.ZERO;

        switch (model) {
            case "FREE" -> {
                breakdown.add(new FeeLineItem("Free parking", 1L, BigDecimal.ZERO, BigDecimal.ZERO));
            }
            case "FLAT_PER_ENTRY" -> {
                totalFee = baseFee;
                breakdown.add(new FeeLineItem("Flat entry fee", 1L, baseFee, baseFee));
                if (overnightFee != null && overnightFee.compareTo(BigDecimal.ZERO) > 0 && overnightNights > 0) {
                    BigDecimal overnightTotal = overnightFee.multiply(BigDecimal.valueOf(overnightNights));
                    totalFee = totalFee.add(overnightTotal);
                    breakdown.add(new FeeLineItem(
                            "Overnight surcharge", overnightNights, overnightFee, overnightTotal));
                }
            }
            case "DAILY" -> {
                totalFee = baseFee.multiply(BigDecimal.valueOf(billableDays));
                breakdown.add(new FeeLineItem("Daily rate (24h blocks)", billableDays, baseFee, totalFee));
            }
            case "HOURLY" -> {
                long remainingHours = billableHours;
                int dayIndex = 1;
                while (remainingHours > 0) {
                    long blockHours = Math.min(24L, remainingHours);
                    BigDecimal blockRaw = baseFee;
                    long additional = blockHours - 1L;
                    if (additional > 0) {
                        blockRaw = blockRaw.add(extraHourFee.multiply(BigDecimal.valueOf(additional)));
                    }

                    if (dailyMaxFee != null && blockRaw.compareTo(dailyMaxFee) > 0) {
                        BigDecimal saved = blockRaw.subtract(dailyMaxFee);
                        dailyCapSavings = dailyCapSavings.add(saved);
                        totalFee = totalFee.add(dailyMaxFee);
                        String label = billableHours > 24
                                ? "Day " + dayIndex + " capped at daily max"
                                : "Daily maximum cap applied";
                        breakdown.add(new FeeLineItem(label, 1L, dailyMaxFee, dailyMaxFee));
                    } else {
                        totalFee = totalFee.add(blockRaw);
                        if (dayIndex == 1 && billableHours <= 24) {
                            breakdown.add(new FeeLineItem("First hour (base fee)", 1L, baseFee, baseFee));
                            if (additional > 0) {
                                BigDecimal addAmt = extraHourFee.multiply(BigDecimal.valueOf(additional));
                                breakdown.add(new FeeLineItem("Additional hours", additional, extraHourFee, addAmt));
                            }
                        } else {
                            breakdown.add(new FeeLineItem(
                                    "Day " + dayIndex + " (" + blockHours + "h)",
                                    1L,
                                    blockRaw,
                                    blockRaw));
                        }
                    }
                    remainingHours -= blockHours;
                    dayIndex++;
                }

                if (dailyMaxFee == null
                        && overnightFee != null
                        && overnightFee.compareTo(BigDecimal.ZERO) > 0
                        && overnightNights > 0) {
                    BigDecimal overnightTotal = overnightFee.multiply(BigDecimal.valueOf(overnightNights));
                    totalFee = totalFee.add(overnightTotal);
                    breakdown.add(new FeeLineItem(
                            "Overnight surcharge", overnightNights, overnightFee, overnightTotal));
                }
            }
            default -> throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Unsupported pricing model: " + model);
        }

        boolean monthlyPassRecommended = monthlyFee != null
                && monthlyFee.compareTo(BigDecimal.ZERO) > 0
                && totalFee.compareTo(monthlyFee) > 0;

        return new FeeCalculationResponse(
                plotId,
                rule.getVehicleType().getVehicleTypeId(),
                rule.getVehicleType().getDisplayName(),
                model,
                currency,
                resolvedMinutes,
                billableHours,
                billableDays,
                overnightNights,
                dailyCapSavings,
                totalFee,
                monthlyFee,
                monthlyPassRecommended,
                breakdown);
    }

    private long resolveDurationMinutes(
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            Long durationMinutes) {
        if (checkInTime != null || checkOutTime != null) {
            if (checkInTime == null || checkOutTime == null) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Both checkInTime and checkOutTime are required when specifying timestamps.");
            }
            if (!checkOutTime.isAfter(checkInTime)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "checkOutTime must be after checkInTime.");
            }
            long mins = Duration.between(checkInTime, checkOutTime).toMinutes();
            if (mins < 1 || mins > MAX_DURATION_MINUTES) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Session duration must be between 1 minute and 365 days.");
            }
            return mins;
        }
        if (durationMinutes == null || durationMinutes < 1 || durationMinutes > MAX_DURATION_MINUTES) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Provide checkInTime/checkOutTime or durationMinutes between 1 and 525600.");
        }
        return durationMinutes;
    }

    private long countOvernightNights(
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            long resolvedMinutes) {
        if (checkInTime != null && checkOutTime != null) {
            LocalDate startDate = checkInTime.toLocalDate();
            LocalDate endDate = checkOutTime.toLocalDate();
            long nights = 0L;
            for (LocalDate d = startDate.minusDays(1); !d.isAfter(endDate); d = d.plusDays(1)) {
                LocalDateTime windowStart = LocalDateTime.of(d, LocalTime.of(22, 0));
                LocalDateTime windowEnd = LocalDateTime.of(d.plusDays(1), LocalTime.of(6, 0));
                if (checkInTime.isBefore(windowEnd) && checkOutTime.isAfter(windowStart)) {
                    nights++;
                }
            }
            long dateDiff = ChronoUnit.DAYS.between(startDate, endDate);
            return Math.max(nights, dateDiff);
        }
        return resolvedMinutes >= 1440L ? (resolvedMinutes / 1440L) : 0L;
    }

    private static BigDecimal nonNullZero(BigDecimal val) {
        return val == null ? BigDecimal.ZERO : val;
    }
}
