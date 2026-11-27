package com.parking_service.parking_service.parkingplot;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Vehicle type fee schedule rule mapped to {@code parking_plot_vehicle_fee}.
 */
@Entity
@Table(name = "parking_plot_vehicle_fee")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ParkingPlotVehicleFee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "plot_fee_id", nullable = false)
    private Integer plotFeeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plot_id", referencedColumnName = "plot_id", nullable = false)
    private ParkingPlot plot;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id", nullable = false)
    private VehicleType vehicleType;

    @Column(name = "capacity")
    private Integer capacity;

    @Builder.Default
    @Column(name = "pricing_model", nullable = false, length = 20)
    private String pricingModel = "HOURLY";

    @Builder.Default
    @Column(name = "base_fee", nullable = false, precision = 12, scale = 0)
    private BigDecimal baseFee = BigDecimal.ZERO;

    @Column(name = "extra_hour_fee", precision = 12, scale = 0)
    private BigDecimal extraHourFee;

    @Column(name = "daily_max_fee", precision = 12, scale = 0)
    private BigDecimal dailyMaxFee;

    @Column(name = "overnight_fee", precision = 12, scale = 0)
    private BigDecimal overnightFee;

    @Column(name = "monthly_fee", precision = 12, scale = 0)
    private BigDecimal monthlyFee;

    @Builder.Default
    @Column(name = "currency", nullable = false, length = 10)
    private String currency = "VND";

    @Column(name = "fee_note", length = 255)
    private String feeNote;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
