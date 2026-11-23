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

/**
 * Represents a parking slot entity within a specific parking area.
 * Holds information about slot status and types.
 * Maps to the "Parking_slot" database table.
 */
@Entity
@Table(name = "Parking_slot")
@Getter
@Setter
@NoArgsConstructor
public class Parkingslot implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the parking slot.
     * Maps to the "slot_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "slot_id")
    private Integer slotId;

    /**
     * Code used to visually identify the slot.
     * Maps to the "slot_code" column.
     */
    @Basic(optional = false)
    @Column(name = "slot_code")
    private String slotCode;

    /**
     * Flag indicating whether this slot is currently active (available for assignment).
     * Prefer disable/archive over destructive deletion.
     */
    @Column(name = "is_active")
    private Boolean isActive = true;

    /**
     * Type designation of the slot.
     * Maps to the "slot_type" column.
     */
    @Basic(optional = false)
    @Column(name = "slot_type")
    private String slotType;

    /**
     * Current availability status of the slot.
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * Timestamp when the slot record was created.
     * Maps to the "created_at" column.
     */
    @Column(name = "created_at", insertable = false, updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * List of bookings associated with this slot.
     * Mapped by the "slotId" field in the Booking entity.
     */
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "slotId")
    private List<Booking> bookingList;

    /**
     * Area containing this slot.
     * Maps to the "area_id" foreign key column.
     */
    @JoinColumn(name = "area_id", referencedColumnName = "area_id")
    @ManyToOne(optional = false)
    private Parkingarea areaId;

    /**
     * Designated vehicle type allowed in this slot.
     * Maps to the "vehicle_type_id" foreign key column.
     */
    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = true)
    private Vehicletype vehicleTypeId;

    /**
     * Applicable rate plan/pricing rule for this slot.
     * Maps to the "rate_plan_id" foreign key column.
     */
    @JoinColumn(name = "rate_plan_id", referencedColumnName = "rule_id")
    @ManyToOne(optional = true)
    private Pricingrules ratePlanId;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Constructor for creating a Parkingslot instance with a specific ID.
     *
     * @param slotId Unique identifier of the slot.
     */
    public Parkingslot(Integer slotId) {
        this.slotId = slotId;
    }

    /* ── Overrides ──────────────────────────────────── */

    /**
     * Calculates the hash code based on the slot ID.
     *
     * @return The computed hash code.
     */
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (slotId != null ? slotId.hashCode() : 0);
        return hash;
    }

    /**
     * Compares this instance with another object for equality based on the slot ID.
     *
     * @param object The object to compare against.
     * @return True if both objects represent the same database row, false otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Parkingslot)) {
            return false;
        }
        Parkingslot other = (Parkingslot) object;
        if ((this.slotId == null && other.slotId != null) || (this.slotId != null && !this.slotId.equals(other.slotId))) {
            return false;
        }
        return true;
    }

    /**
     * Returns a string representation of the parking slot entry.
     *
     * @return A formatted string containing the slot ID.
     */
    @Override
    public String toString() {
        return "dto.Parkingslot[ slotId=" + slotId + " ]";
    }
}
