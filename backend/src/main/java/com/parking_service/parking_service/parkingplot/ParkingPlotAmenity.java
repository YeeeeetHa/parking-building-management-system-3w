package com.parking_service.parking_service.parkingplot;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Plot amenity tag entity mapped to {@code parking_plot_amenity}.
 */
@Entity
@Table(name = "parking_plot_amenity")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ParkingPlotAmenity {

    @EmbeddedId
    @EqualsAndHashCode.Include
    private ParkingPlotAmenityId id;

    @MapsId("plotId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plot_id", referencedColumnName = "plot_id", nullable = false)
    private ParkingPlot plot;

    public ParkingPlotAmenity(ParkingPlot plot, String amenityCode) {
        this.plot = plot;
        this.id = new ParkingPlotAmenityId(plot.getPlotId(), amenityCode);
    }

    public String getAmenityCode() {
        return id != null ? id.getAmenityCode() : null;
    }

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class ParkingPlotAmenityId implements Serializable {

        @Column(name = "plot_id", nullable = false)
        private Integer plotId;

        @Column(name = "amenity_code", nullable = false, length = 30)
        private String amenityCode;
    }
}
