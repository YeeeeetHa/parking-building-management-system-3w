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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Represents a vehicle category (Motorbike, Sedan, SUV, etc.).
 * Maps to the {@code vehicle_type} table.
 */
@Entity
@Table(name = "vehicle_type")
@Getter
@Setter
@NoArgsConstructor
public class Vehicletype implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "vehicle_type_id")
    private Integer vehicleTypeId;

    @Basic(optional = false)
    @Column(name = "type_name")
    private String typeName;

    @Column(name = "description")
    private String description;

    @Basic(optional = false)
    @Column(name = "is_active")
    private Boolean isActive = Boolean.TRUE;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "vehicleTypeId")
    private List<Pricingrules> pricingrulesList;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "vehicleTypeId")
    private List<Vehicle> vehicleList;

    public Vehicletype(Integer vehicleTypeId) {
        this.vehicleTypeId = vehicleTypeId;
    }

    public Boolean getIsActive() {
        return isActive == null ? Boolean.TRUE : isActive;
    }

    @Override
    public int hashCode() {
        return vehicleTypeId != null ? vehicleTypeId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Vehicletype)) {
            return false;
        }
        Vehicletype other = (Vehicletype) object;
        return !((this.vehicleTypeId == null && other.vehicleTypeId != null)
                || (this.vehicleTypeId != null && !this.vehicleTypeId.equals(other.vehicleTypeId)));
    }

    @Override
    public String toString() {
        return "dto.Vehicletype[ vehicleTypeId=" + vehicleTypeId + " ]";
    }
}
