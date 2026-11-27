package com.parking_service.parking_service.parkingplot;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Vehicle category lookup entity mapped to {@code vehicle_type}.
 */
@Entity
@Table(name = "vehicle_type")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class VehicleType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "vehicle_type_id", nullable = false)
    private Short vehicleTypeId;

    @Column(name = "code", nullable = false, length = 30, unique = true)
    private String code;

    @Column(name = "display_name", nullable = false, length = 60)
    private String displayName;

    @Builder.Default
    @Column(name = "icon_name", nullable = false, length = 40)
    private String iconName = "bi-car-front-fill";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "sort_order", nullable = false)
    private Short sortOrder = 0;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
