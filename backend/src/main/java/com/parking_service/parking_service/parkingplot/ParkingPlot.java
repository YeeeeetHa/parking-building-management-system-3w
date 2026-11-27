package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.account.Account;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Parking plot listing entity mapped to {@code parking_plot}.
 */
@Entity
@Table(name = "parking_plot")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ParkingPlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "plot_id", nullable = false)
    private Integer plotId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_account_id", referencedColumnName = "account_id", nullable = false)
    private Account owner;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "address_line", nullable = false, length = 255)
    private String addressLine;

    @Column(name = "ward_district", length = 120)
    private String wardDistrict;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "total_capacity")
    private Integer totalCapacity;

    @Column(name = "operating_hours", length = 120)
    private String operatingHours;

    @Builder.Default
    @Column(name = "is_open_24h", nullable = false)
    private boolean open24h = false;

    @Column(name = "contact_phone", length = 20)
    private String contactPhone;

    @Column(name = "additional_info", length = 2000)
    private String additionalInfo;

    @Builder.Default
    @Column(name = "status", nullable = false, length = 20)
    private String status = "PUBLISHED";

    @Column(name = "moderation_note", length = 1000)
    private String moderationNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moderated_by_account_id", referencedColumnName = "account_id")
    private Account moderatedBy;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Builder.Default
    @OneToMany(mappedBy = "plot", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("plotFeeId ASC")
    private List<ParkingPlotVehicleFee> vehicleFees = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "plot", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ParkingPlotAmenity> amenities = new LinkedHashSet<>();

    @Builder.Default
    @OneToMany(mappedBy = "plot", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC, photoId ASC")
    private List<ParkingPlotPhoto> photos = new ArrayList<>();

    @PreUpdate
    void touchUpdatedAt() {
        this.updatedAt = LocalDateTime.now();
    }
}
