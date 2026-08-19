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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a specific area or zone within the parking facility.
 * Groups parking slots and defines their assigned vehicle types.
 * Maps to the "Parking_area" database table.
 */
@Entity
@Table(name = "Parking_area")
@XmlRootElement
public class Parkingarea implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the parking area.
     * Maps to the "area_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "area_id")
    private Integer areaId;

    /**
     * Short alphanumeric code identifying the area.
     * Maps to the "area_code" column.
     */
    @Basic(optional = false)
    @Column(name = "area_code")
    private String areaCode;

    /**
     * Textual description of the area's location or features.
     * Maps to the "description" column.
     */
    @Column(name = "description")
    private String description;

    /**
     * Identifier of the vehicle type designated for this area.
     * Maps to the "vehicle_type_id" column.
     */
    @Column(name = "vehicle_type_id")
    private Integer vehicleTypeId;

    /**
     * The floor that this area belongs to.
     * Maps to the "floor_id" foreign key column.
     */
    @JoinColumn(name = "floor_id", referencedColumnName = "floor_id")
    @ManyToOne(optional = true)
    private Floor floorId;

    @Column(name = "status")
    private String status = "ACTIVE";

    /**
     * Flag indicating whether this area is active (available for booking).
     * Prefer disable/archive over destructive deletion.
     */
    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "map_layout")
    private String mapLayout = "STANDARD_CAR";

    /**
     * Timestamp when the zone was created.
     * Maps to the "created_at" column.
     */
    @Column(name = "created_at", insertable = false, updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * List of parking slots contained within this area.
     * Mapped by the "areaId" field in the Parkingslot entity.
     */
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "areaId")
    private List<Parkingslot> parkingslotList;

    /* ── Constructors ───────────────────────────────── */

    public Parkingarea() {}

    /* ── Getters and Setters ────────────────────────── */

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    /**
     * Retrieves the area identifier.
     *
     * @return The area ID.
     */
    public Integer getAreaId() { return areaId; }

    /**
     * Sets the area identifier.
     *
     * @param areaId The new area ID.
     */
    public void setAreaId(Integer areaId) { this.areaId = areaId; }

    /**
     * Retrieves the area code.
     *
     * @return The area code string.
     */
    public String getAreaCode() { return areaCode; }

    /**
     * Sets the area code.
     *
     * @param areaCode The new area code string.
     */
    public void setAreaCode(String areaCode) { this.areaCode = areaCode; }

    /**
     * Retrieves the area description.
     *
     * @return The description string.
     */
    public String getDescription() { return description; }

    /**
     * Sets the area description.
     *
     * @param description The new description string.
     */
    public void setDescription(String description) { this.description = description; }

    /**
     * Retrieves the assigned vehicle type identifier.
     *
     * @return The vehicle type ID.
     */
    public Integer getVehicleTypeId() { return vehicleTypeId; }

    /**
     * Sets the assigned vehicle type identifier.
     *
     * @param vehicleTypeId The new vehicle type ID.
     */
    public void setVehicleTypeId(Integer vehicleTypeId) { this.vehicleTypeId = vehicleTypeId; }

    /**
     * Retrieves the floor this area belongs to.
     *
     * @return the Floor entity or null
     */
    public Floor getFloorId() { return floorId; }

    /**
     * Sets the floor this area belongs to.
     *
     * @param floorId the Floor entity to set
     */
    public void setFloorId(Floor floorId) { this.floorId = floorId; }

    public String getStatus() {
        return status != null ? status : (Boolean.FALSE.equals(isActive) ? "INACTIVE" : "ACTIVE");
    }

    public void setStatus(String status) {
        this.status = status;
        this.isActive = "ACTIVE".equalsIgnoreCase(status);
    }

    /**
     * Returns whether the area is active and can be used for bookings.
     *
     * @return true when active; false when disabled
     */
    public Boolean getIsActive() { return "ACTIVE".equalsIgnoreCase(getStatus()); }

    /**
     * Sets the active state of the area. Prefer disabling to deletion.
     *
     * @param isActive true to mark active, false to disable
     */
    public void setIsActive(Boolean isActive) { 
        this.isActive = isActive;
        this.status = (Boolean.TRUE.equals(isActive) ? "ACTIVE" : "INACTIVE");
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
    public void setMapLayout(String mapLayout) { this.mapLayout = mapLayout; }

    /**
     * Retrieves the list of associated parking slots.
     * Excluded from XML serialization to prevent cyclic references.
     *
     * @return The collection of parking slots.
     */
    @XmlTransient
    public List<Parkingslot> getParkingslotList() { return parkingslotList; }

    /**
     * Sets the list of associated parking slots.
     *
     * @param parkingslotList The new collection of parking slots.
     */
    public void setParkingslotList(List<Parkingslot> parkingslotList) { this.parkingslotList = parkingslotList; }
}
