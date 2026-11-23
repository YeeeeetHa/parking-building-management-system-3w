package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Represents a parking building structure within the management system.
 * Maps to the {@code building} table.
 */
@Entity
@Table(name = "building")
@Getter
@Setter
@NoArgsConstructor
public class Building implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "building_id")
    private Integer buildingId;

    @Basic(optional = false)
    @Column(name = "code")
    private String code;

    @Basic(optional = false)
    @Column(name = "name")
    private String name;

    @Column(name = "address")
    private String address;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(mappedBy = "buildingId")
    private List<Floor> floorList;

    public Building(Integer buildingId) {
        this.buildingId = buildingId;
    }

    public String getStatus() {
        return status != null ? status : "ACTIVE";
    }

    @Override
    public int hashCode() {
        return buildingId != null ? buildingId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Building)) {
            return false;
        }
        Building other = (Building) object;
        return !((this.buildingId == null && other.buildingId != null)
                || (this.buildingId != null && !this.buildingId.equals(other.buildingId)));
    }

    @Override
    public String toString() {
        return "dto.Building[ buildingId=" + buildingId + " ]";
    }
}
