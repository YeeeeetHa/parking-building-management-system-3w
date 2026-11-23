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
 * Represents a physical parking slot within a parking area.
 * Maps to the {@code parking_slot} table.
 */
@Entity
@Table(name = "parking_slot")
@Getter
@Setter
@NoArgsConstructor
public class Parkingslot implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "slot_id")
    private Integer slotId;

    @Basic(optional = false)
    @Column(name = "slot_code")
    private String slotCode;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "EMPTY";

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "slotId")
    private List<Booking> bookingList;

    @JoinColumn(name = "area_id", referencedColumnName = "area_id")
    @ManyToOne(optional = false)
    private Parkingarea areaId;

    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = true)
    private Vehicletype vehicleTypeId;

    public Parkingslot(Integer slotId) {
        this.slotId = slotId;
    }

    @Transient
    public Vehicletype getEffectiveVehicleType() {
        if (vehicleTypeId != null) {
            return vehicleTypeId;
        }
        return areaId != null ? areaId.getVehicleType() : null;
    }

    @Transient
    public String getEffectiveSlotType() {
        Vehicletype vt = getEffectiveVehicleType();
        return vt != null ? vt.getTypeName() : null;
    }

    @Transient
    public String getSlotType() {
        return getEffectiveSlotType();
    }

    @Transient
    public Boolean getIsActive() {
        return !"DISABLED".equalsIgnoreCase(status);
    }

    @Transient
    public void setIsActive(Boolean isActive) {
        if (Boolean.FALSE.equals(isActive)) {
            this.status = "DISABLED";
        } else if ("DISABLED".equalsIgnoreCase(this.status) || this.status == null) {
            this.status = "EMPTY";
        }
    }

    @Override
    public int hashCode() {
        return slotId != null ? slotId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Parkingslot)) {
            return false;
        }
        Parkingslot other = (Parkingslot) object;
        return !((this.slotId == null && other.slotId != null)
                || (this.slotId != null && !this.slotId.equals(other.slotId)));
    }

    @Override
    public String toString() {
        return "dto.Parkingslot[ slotId=" + slotId + " ]";
    }
}
