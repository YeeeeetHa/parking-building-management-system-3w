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
 * Staff entity mapping for system administrators, managers, and attendants.
 * Maps to the {@code staff} table.
 */
@Entity
@Table(name = "staff")
@Getter
@Setter
@NoArgsConstructor
public class Staff implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "staff_id")
    private Integer staffId;

    @Basic(optional = false)
    @Column(name = "name")
    private String name;

    @Column(name = "phone")
    private String phone;

    @Basic(optional = false)
    @Column(name = "email")
    private String email;

    @Basic(optional = false)
    @Column(name = "role")
    private String role;

    @Basic(optional = false)
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "profile_picture")
    private String profilePicture;

    @Column(name = "description")
    private String description;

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

    @OneToMany(mappedBy = "checkInByStaff")
    private List<Ticket> checkedInTickets;

    @OneToMany(mappedBy = "checkOutByStaff")
    private List<Ticket> checkedOutTickets;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "staffId")
    private List<Parkinglog> parkinglogList;

    @OneToMany(mappedBy = "createdByStaff")
    private List<OperationalException> createdExceptionList;

    @OneToMany(mappedBy = "handledByStaff")
    private List<OperationalException> handledExceptionList;

    @OneToMany(mappedBy = "staffId")
    private List<Auditlog> auditlogList;

    public Staff(Integer staffId) {
        this.staffId = staffId;
    }

    @Override
    public int hashCode() {
        return staffId != null ? staffId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Staff)) {
            return false;
        }
        Staff other = (Staff) object;
        return !((this.staffId == null && other.staffId != null)
                || (this.staffId != null && !this.staffId.equals(other.staffId)));
    }

    @Override
    public String toString() {
        return "dto.Staff[ staffId=" + staffId + " ]";
    }
}
