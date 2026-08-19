package dto;

import java.io.Serializable;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents the floor entity within a parking building.
 * Belongs to a Building and contains multiple Parkingarea (zones).
 * Maps to the "Floor" database table.
 */
@Entity
@Table(name = "Floor")
@XmlRootElement
public class Floor implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "floor_id")
    private Integer floorId;

    @Basic(optional = false)
    @Column(name = "floor_code")
    private String floorCode;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "status")
    private String status = "ACTIVE";

    @Column(name = "is_active")
    private Boolean isActive = true;

    /**
     * Timestamp when the floor record was created.
     * Maps to the "created_at" column.
     */
    @Column(name = "created_at", insertable = false, updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Parent building that this floor belongs to.
     * Maps to the "building_id" foreign key column.
     */
    @JoinColumn(name = "building_id", referencedColumnName = "building_id")
    @ManyToOne(optional = true)
    private Building buildingId;

    public Floor() { }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    public Building getBuildingId() { return buildingId; }
    public void setBuildingId(Building buildingId) { this.buildingId = buildingId; }

    public Integer getFloorId() { return floorId; }
    public void setFloorId(Integer floorId) { this.floorId = floorId; }

    public String getFloorCode() { return floorCode; }
    public void setFloorCode(String floorCode) { this.floorCode = floorCode; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getStatus() { 
        return status != null ? status : (Boolean.FALSE.equals(isActive) ? "INACTIVE" : "ACTIVE"); 
    }

    public void setStatus(String status) { 
        this.status = status;
        this.isActive = "ACTIVE".equalsIgnoreCase(status);
    }

    public Boolean getIsActive() { 
        return "ACTIVE".equalsIgnoreCase(getStatus()); 
    }

    public void setIsActive(Boolean isActive) { 
        this.isActive = isActive;
        this.status = (Boolean.TRUE.equals(isActive) ? "ACTIVE" : "INACTIVE");
    }
}