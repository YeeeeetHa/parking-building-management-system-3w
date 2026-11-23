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
 * Represents a customer entity (REGISTERED or GUEST) within the system.
 * Maps to the {@code customer} table.
 */
@Entity
@Table(name = "customer")
@Getter
@Setter
@NoArgsConstructor
public class Customer implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "customer_id")
    private Integer customerId;

    @Basic(optional = false)
    @Column(name = "account_type")
    private String accountType = "REGISTERED";

    @Basic(optional = false)
    @Column(name = "name")
    private String name;

    @Column(name = "email")
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "identity_card")
    private String identityCard;

    @Column(name = "address")
    private String address;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Basic(optional = false)
    @Column(name = "failed_attempts")
    private Integer failedAttempts = 0;

    @Column(name = "locked_until")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lockedUntil;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "customerId")
    private List<Vehicle> vehicleList;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "customer")
    private List<MonthlyPass> monthlyPassList;

    @OneToMany(mappedBy = "customer")
    private List<Booking> bookingList;

    @OneToMany(mappedBy = "customer")
    private List<SupportCase> supportCaseList;

    public Customer(Integer customerId) {
        this.customerId = customerId;
    }

    @Override
    public int hashCode() {
        return customerId != null ? customerId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Customer)) {
            return false;
        }
        Customer other = (Customer) object;
        return !((this.customerId == null && other.customerId != null)
                || (this.customerId != null && !this.customerId.equals(other.customerId)));
    }

    @Override
    public String toString() {
        return "dto.Customer[ customerId=" + customerId + " ]";
    }
}
