package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;

/**
 * Represents a parking zone/area within a floor.
 * Maps to the {@code parking_area} table.
 */
@Entity
@Table(name = "parking_area")
@Getter
@Setter
@NoArgsConstructor
public class Parkingarea implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "area_id")
    private Integer areaId;

    @Basic(optional = false)
    @Column(name = "area_code")
    private String areaCode;

    @Column(name = "description")
    private String description;

    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = true)
    private Vehicletype vehicleType;

    @JoinColumn(name = "floor_id", referencedColumnName = "floor_id")
    @ManyToOne(optional = false)
    private Floor floorId;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Basic(optional = false)
    @Column(name = "map_layout")
    private String mapLayout = "STANDARD_CAR";

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "areaId")
    private List<Parkingslot> parkingslotList;

    public Parkingarea(Integer areaId) {
        this.areaId = areaId;
    }

    public String getStatus() {
        return status != null ? status : "ACTIVE";
    }

    public void setStatus(String status) {
        this.status = status != null ? status.trim().toUpperCase() : "ACTIVE";
    }

    @Transient
    public Integer getVehicleTypeId() {
        return vehicleType != null ? vehicleType.getVehicleTypeId() : null;
    }

    @Transient
    public void setVehicleTypeId(Integer id) {
        if (id == null) {
            this.vehicleType = null;
        } else if (this.vehicleType == null || !id.equals(this.vehicleType.getVehicleTypeId())) {
            this.vehicleType = new Vehicletype(id);
        }
    }

    @Transient
    public Boolean getIsActive() {
        return "ACTIVE".equalsIgnoreCase(getStatus());
    }

    @Transient
    public void setIsActive(Boolean isActive) {
        this.status = Boolean.TRUE.equals(isActive) ? "ACTIVE" : "INACTIVE";
    }

    public String getMapLayout() {
        if (mapLayout != null && !mapLayout.trim().isEmpty() && !"STANDARD_CAR".equalsIgnoreCase(mapLayout)) {
            return mapLayout;
        }
        if (description != null) {
            String d = description.toLowerCase();
            if (d.contains("motorbike") || d.contains("motor")) return "MOTORBIKE_COMPACT";
            if (d.contains("suv") || d.contains("truck")) return "LARGE_SUV_TRUCK";
            if (d.contains("ev") || d.contains("charging") || d.contains("vip")) return "VIP_CHARGING";
        }
        return mapLayout == null ? "STANDARD_CAR" : mapLayout;
    }

    @Override
    public int hashCode() {
        return areaId != null ? areaId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Parkingarea)) {
            return false;
        }
        Parkingarea other = (Parkingarea) object;
        return !((this.areaId == null && other.areaId != null)
                || (this.areaId != null && !this.areaId.equals(other.areaId)));
    }

    @Override
    public String toString() {
        return "dto.Parkingarea[ areaId=" + areaId + " ]";
    }
}
