package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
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
import javax.persistence.Transient;

/**
 * Represents a floor within a parking building.
 * Maps to the {@code floor} table.
 */
@Entity
@Table(name = "floor")
@Getter
@Setter
@NoArgsConstructor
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

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @JoinColumn(name = "building_id", referencedColumnName = "building_id")
    @ManyToOne(optional = false)
    private Building buildingId;

    public Floor(Integer floorId) {
        this.floorId = floorId;
    }

    public String getStatus() {
        return status != null ? status : "ACTIVE";
    }

    public void setStatus(String status) {
        this.status = status != null ? status.trim().toUpperCase() : "ACTIVE";
    }

    @Transient
    public Boolean getIsActive() {
        return "ACTIVE".equalsIgnoreCase(getStatus());
    }

    @Transient
    public void setIsActive(Boolean isActive) {
        this.status = Boolean.TRUE.equals(isActive) ? "ACTIVE" : "INACTIVE";
    }

    @Override
    public int hashCode() {
        return floorId != null ? floorId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Floor)) {
            return false;
        }
        Floor other = (Floor) object;
        return !((this.floorId == null && other.floorId != null)
                || (this.floorId != null && !this.floorId.equals(other.floorId)));
    }

    @Override
    public String toString() {
        return "dto.Floor[ floorId=" + floorId + " ]";
    }
}
