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
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Canonical vehicle registry entity.
 * Maps to the {@code vehicle} table.
 */
@Entity
@Table(name = "vehicle")
@NamedQuery(name = "Vehicle.findByLicensePlate", query = "SELECT v FROM Vehicle v WHERE v.licensePlate = :licensePlate")
@Getter
@Setter
@NoArgsConstructor
public class Vehicle implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "vehicle_id")
    private Integer vehicleId;

    @Basic(optional = false)
    @Column(name = "license_plate")
    private String licensePlate;

    @Column(name = "model")
    private String model;

    @Column(name = "color")
    private String color;

    @Column(name = "registration_card")
    private String registrationCard;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(mappedBy = "vehicleId")
    private List<Ticket> ticketList;

    @OneToMany(mappedBy = "vehicle")
    private List<Booking> bookingList;

    @OneToMany(mappedBy = "vehicle")
    private List<MonthlyPass> monthlyPassList;

    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer customerId;

    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleTypeId;

    public Vehicle(Integer vehicleId) {
        this.vehicleId = vehicleId;
    }

    @Override
    public int hashCode() {
        return vehicleId != null ? vehicleId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Vehicle)) {
            return false;
        }
        Vehicle other = (Vehicle) object;
        return !((this.vehicleId == null && other.vehicleId != null)
                || (this.vehicleId != null && !this.vehicleId.equals(other.vehicleId)));
    }

    @Override
    public String toString() {
        return "dto.Vehicle[ vehicleId=" + vehicleId + " ]";
    }
}
