package com.parking_service.parking_service.parkingplot.fee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.parkingplot.ParkingPlotVehicleFee;
import com.parking_service.parking_service.parkingplot.VehicleType;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ParkingFeeCalculatorEngineTest {

    private final ParkingFeeCalculatorEngine engine = new ParkingFeeCalculatorEngine();

    private static VehicleType sedanType() {
        return VehicleType.builder().vehicleTypeId((short) 3).code("CAR_4_SEAT").displayName("4-Seat Car / Sedan").build();
    }

    @Test
    void calculatesHourlyWithExtraHoursAndDailyCap() {
        ParkingPlotVehicleFee rule = ParkingPlotVehicleFee.builder()
                .vehicleType(sedanType())
                .pricingModel("HOURLY")
                .baseFee(new BigDecimal("20000"))
                .extraHourFee(new BigDecimal("15000"))
                .dailyMaxFee(new BigDecimal("150000"))
                .monthlyFee(new BigDecimal("1500000"))
                .currency("VND")
                .build();

        // 3h45m -> 4 billable hours = 20k + 3*15k = 65k
        FeeCalculationResponse shortStay = engine.calculate(
                12, rule,
                LocalDateTime.of(2026, 11, 27, 8, 30),
                LocalDateTime.of(2026, 11, 27, 12, 15),
                null);
        assertThat(shortStay.billableHours()).isEqualTo(4);
        assertThat(shortStay.totalFee()).isEqualByComparingTo("65000");
        assertThat(shortStay.dailyCapSavings()).isEqualByComparingTo("0");
        assertThat(shortStay.monthlyPassRecommended()).isFalse();

        // 15 hours -> raw 20k + 14*15k = 230k -> capped at 150k (saved 80k)
        FeeCalculationResponse cappedStay = engine.calculate(12, rule, null, null, 900L);
        assertThat(cappedStay.billableHours()).isEqualTo(15);
        assertThat(cappedStay.totalFee()).isEqualByComparingTo("150000");
        assertThat(cappedStay.dailyCapSavings()).isEqualByComparingTo("80000");
    }

    @Test
    void calculatesFlatPerEntryWithOvernightAndDailyAndFree() {
        ParkingPlotVehicleFee flat = ParkingPlotVehicleFee.builder()
                .vehicleType(VehicleType.builder().vehicleTypeId((short) 1).code("MOTORBIKE").displayName("Motorbike").build())
                .pricingModel("FLAT_PER_ENTRY")
                .baseFee(new BigDecimal("5000"))
                .overnightFee(new BigDecimal("15000"))
                .monthlyFee(new BigDecimal("120000"))
                .currency("VND")
                .build();

        FeeCalculationResponse overnight = engine.calculate(
                1, flat,
                LocalDateTime.of(2026, 11, 27, 20, 0),
                LocalDateTime.of(2026, 11, 28, 7, 0),
                null);
        assertThat(overnight.overnightNights()).isEqualTo(1);
        assertThat(overnight.totalFee()).isEqualByComparingTo("20000");

        ParkingPlotVehicleFee daily = ParkingPlotVehicleFee.builder()
                .vehicleType(sedanType())
                .pricingModel("DAILY")
                .baseFee(new BigDecimal("100000"))
                .monthlyFee(new BigDecimal("250000"))
                .currency("VND")
                .build();
        FeeCalculationResponse multiDay = engine.calculate(6, daily, null, null, 3L * 1440L + 60L);
        assertThat(multiDay.billableDays()).isEqualTo(4);
        assertThat(multiDay.totalFee()).isEqualByComparingTo("400000");
        assertThat(multiDay.monthlyPassRecommended()).isTrue();

        ParkingPlotVehicleFee free = ParkingPlotVehicleFee.builder()
                .vehicleType(VehicleType.builder().vehicleTypeId((short) 2).code("BICYCLE").displayName("Bicycle").build())
                .pricingModel("FREE")
                .baseFee(BigDecimal.ZERO)
                .currency("VND")
                .build();
        FeeCalculationResponse freeRes = engine.calculate(2, free, null, null, 180L);
        assertThat(freeRes.totalFee()).isEqualByComparingTo("0");
    }

    @Test
    void rejectsInvalidSessionWindow() {
        ParkingPlotVehicleFee free = ParkingPlotVehicleFee.builder()
                .vehicleType(sedanType())
                .pricingModel("FREE")
                .baseFee(BigDecimal.ZERO)
                .build();
        assertThatThrownBy(() -> engine.calculate(
                1, free,
                LocalDateTime.of(2026, 11, 27, 12, 0),
                LocalDateTime.of(2026, 11, 27, 11, 0),
                null))
                .isInstanceOf(ApiException.class);
    }
}
