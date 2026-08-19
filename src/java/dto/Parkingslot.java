package dto;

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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a parking slot entity within a specific parking area.
 * Holds information about slot status and types.
 * Maps to the "Parking_slot" database table.
 */
@Entity
@Table(name = "Parking_slot")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Parkingslot.findAll", query = "SELECT p FROM Parkingslot p"),
    @NamedQuery(name = "Parkingslot.findBySlotId", query = "SELECT p FROM Parkingslot p WHERE p.slotId = :slotId"),
    @NamedQuery(name = "Parkingslot.findBySlotCode", query = "SELECT p FROM Parkingslot p WHERE p.slotCode = :slotCode"),
    @NamedQuery(name = "Parkingslot.findBySlotType", query = "SELECT p FROM Parkingslot p WHERE p.slotType = :slotType"),
    @NamedQuery(name = "Parkingslot.findByStatus", query = "SELECT p FROM Parkingslot p WHERE p.status = :status")})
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
     * Default constructor for creating an empty Parkingslot instance.
     */
    public Parkingslot() {
    }

    /**
     * Constructor for creating a Parkingslot instance with a specific ID.
     *
     * @param slotId Unique identifier of the slot.
     */
    public Parkingslot(Integer slotId) {
        this.slotId = slotId;
    }

    /**
     * Constructor for initializing mandatory fields of the Parkingslot.
     *
     * @param slotId Unique identifier of the slot.
     * @param slotCode Code identifying the slot.
     * @param slotType Type of the slot.
     * @param status Status of the slot.
     */
    public Parkingslot(Integer slotId, String slotCode, String slotType, String status) {
        this.slotId = slotId;
        this.slotCode = slotCode;
        this.slotType = slotType;
        this.status = status;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the slot identifier.
     *
     * @return The slot ID.
     */
    public Integer getSlotId() {
        return slotId;
    }

    /**
     * Sets the slot identifier.
     *
     * @param slotId The new slot ID.
     */
    public void setSlotId(Integer slotId) {
        this.slotId = slotId;
    }

    /**
     * Retrieves the slot code.
     *
     * @return The slot code.
     */
    public String getSlotCode() {
        return slotCode;
    }

    /**
     * Sets the slot code.
     *
     * @param slotCode The new slot code.
     */
    public void setSlotCode(String slotCode) {
        this.slotCode = slotCode;
    }

    /**
     * Returns whether the slot is active (enabled) for assignment.
     *
     * @return true when the slot is enabled
     */
    public Boolean getIsActive() { return isActive; }

    /**
     * Sets whether the slot is active.
     *
     * @param isActive true to enable the slot, false to disable
     */
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    /**
     * Retrieves the slot type.
     *
     * @return The slot type.
     */
    public String getSlotType() {
        return slotType;
    }

    /**
     * Sets the slot type.
     *
     * @param slotType The new slot type.
     */
    public void setSlotType(String slotType) {
        this.slotType = slotType;
    }

    /**
     * Retrieves the slot status.
     *
     * @return The slot status.
     */
    public String getStatus() {
        return status;
    }

    /**
     * Sets the slot status.
     *
     * @param status The new slot status.
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * Retrieves the list of associated bookings.
     * Excluded from XML serialization to prevent cyclic references.
     *
     * @return The collection of bookings.
     */
    @XmlTransient
    public List<Booking> getBookingList() {
        return bookingList;
    }

    /**
     * Sets the list of associated bookings.
     *
     * @param bookingList The new collection of bookings.
     */
    public void setBookingList(List<Booking> bookingList) {
        this.bookingList = bookingList;
    }

    /**
     * Retrieves the associated parking area.
     *
     * @return The parking area entity.
     */
    public Parkingarea getAreaId() {
        return areaId;
    }

    /**
     * Sets the associated parking area.
     *
     * @param areaId The new parking area entity.
     */
    public void setAreaId(Parkingarea areaId) {
        this.areaId = areaId;
    }

    /**
     * Retrieves the designated vehicle type for this slot.
     *
     * @return The Vehicletype entity, or null if unassigned.
     */
    public Vehicletype getVehicleTypeId() {
        return vehicleTypeId;
    }

    /**
     * Sets the designated vehicle type for this slot.
     *
     * @param vehicleTypeId The Vehicletype entity to assign.
     */
    public void setVehicleTypeId(Vehicletype vehicleTypeId) {
        this.vehicleTypeId = vehicleTypeId;
    }

    /**
     * Retrieves the assigned rate plan for this slot.
     *
     * @return The Pricingrules entity, or null if unassigned.
     */
    public Pricingrules getRatePlanId() {
        return ratePlanId;
    }

    /**
     * Sets the assigned rate plan for this slot.
     *
     * @param ratePlanId The Pricingrules entity to assign.
     */
    public void setRatePlanId(Pricingrules ratePlanId) {
        this.ratePlanId = ratePlanId;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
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
