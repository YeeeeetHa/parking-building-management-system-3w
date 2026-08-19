package dto;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a parking building structure within the management system.
 * A Building is the top-level container in the facility hierarchy (Building -> Floor -> Zone -> Slot).
 * Maps to the "Building" database table.
 */
@Entity
@Table(name = "Building")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Building.findAll", query = "SELECT b FROM Building b"),
    @NamedQuery(name = "Building.findByBuildingId", query = "SELECT b FROM Building b WHERE b.buildingId = :buildingId"),
    @NamedQuery(name = "Building.findByCode", query = "SELECT b FROM Building b WHERE b.code = :code"),
    @NamedQuery(name = "Building.findByStatus", query = "SELECT b FROM Building b WHERE b.status = :status")
})
public class Building implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique auto-increment identifier for the building.
     * Maps to the "building_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "building_id")
    private Integer buildingId;

    /**
     * Short unique code identifying the building (e.g., "B01", "B02").
     * Maps to the "code" column.
     */
    @Basic(optional = false)
    @Column(name = "code")
    private String code;

    /**
     * Display name of the building (e.g., "Main Parking Structure").
     * Maps to the "name" column.
     */
    @Basic(optional = false)
    @Column(name = "name")
    private String name;

    /**
     * Physical address or notes about the building location.
     * Maps to the "address" column.
     */
    @Column(name = "address")
    private String address;

    /**
     * Operational status of the building ("ACTIVE" or "INACTIVE").
     * Deactivation is preferred over deletion when floors/slots exist.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    /**
     * Timestamp when the building record was created in the system.
     * Maps to the "created_at" column.
     */
    @Column(name = "created_at", insertable = false, updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * List of floors belonging to this building.
     * Mapped by the "buildingId" field in the Floor entity.
     */
    @OneToMany(mappedBy = "buildingId")
    private List<Floor> floorList;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Default constructor required by JPA specification.
     */
    public Building() {
    }

    /**
     * Constructor for creating a Building with a specific ID.
     *
     * @param buildingId Unique building identifier.
     */
    public Building(Integer buildingId) {
        this.buildingId = buildingId;
    }

    /**
     * Constructor for initializing mandatory fields of a Building.
     *
     * @param buildingId Unique building identifier.
     * @param code Short building code.
     * @param name Display name of the building.
     * @param status Current operational status.
     */
    public Building(Integer buildingId, String code, String name, String status) {
        this.buildingId = buildingId;
        this.code = code;
        this.name = name;
        this.status = status;
    }

    /* ── Getters and Setters ────────────────────────── */

    public Integer getBuildingId() {
        return buildingId;
    }

    public void setBuildingId(Integer buildingId) {
        this.buildingId = buildingId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getStatus() {
        return status != null ? status : "ACTIVE";
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getIsActive() {
        return "ACTIVE".equalsIgnoreCase(getStatus());
    }

    public void setIsActive(Boolean isActive) {
        this.status = (Boolean.TRUE.equals(isActive) ? "ACTIVE" : "INACTIVE");
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Retrieves the floors assigned to this building.
     * Marked XmlTransient to prevent cyclic serialization loops.
     *
     * @return List of associated Floor entities.
     */
    @XmlTransient
    public List<Floor> getFloorList() {
        return floorList;
    }

    public void setFloorList(List<Floor> floorList) {
        this.floorList = floorList;
    }

    /* ── Overrides ──────────────────────────────────── */

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (buildingId != null ? buildingId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Building)) {
            return false;
        }
        Building other = (Building) object;
        if ((this.buildingId == null && other.buildingId != null) || (this.buildingId != null && !this.buildingId.equals(other.buildingId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Building[ buildingId=" + buildingId + " ]";
    }
}
