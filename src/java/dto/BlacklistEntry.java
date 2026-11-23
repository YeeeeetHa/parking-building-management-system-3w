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

/**
 * Unified blacklist and blacklist-report workflow entry.
 * Maps to the {@code blacklist_entry} table.
 */
@Entity
@Table(name = "blacklist_entry")
@Getter
@Setter
@NoArgsConstructor
public class BlacklistEntry implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "blacklist_id")
    private Integer blacklistId;

    @Basic(optional = false)
    @Column(name = "entry_type")
    private String entryType = "MANUAL"; // MANUAL | REPORTED | FINANCIAL

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE"; // PENDING_REVIEW | ACTIVE | REJECTED | REVOKED

    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer customer;

    @JoinColumn(name = "vehicle_id", referencedColumnName = "vehicle_id")
    @ManyToOne(optional = true)
    private Vehicle vehicle;

    @JoinColumn(name = "source_debt_id", referencedColumnName = "overstay_debt_id")
    @ManyToOne(optional = true)
    private OverstayDebt sourceDebt;

    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    @Column(name = "subject_name")
    private String subjectName;

    @Column(name = "subject_email")
    private String subjectEmail;

    @Column(name = "subject_plate")
    private String subjectPlate;

    @Basic(optional = false)
    @Column(name = "reason")
    private String reason;

    @Column(name = "evidence_url")
    private String evidenceUrl;

    @JoinColumn(name = "reported_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff reportedByStaff;

    @JoinColumn(name = "reviewed_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff reviewedByStaff;

    @Column(name = "reviewed_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date reviewedAt;

    @Column(name = "review_note")
    private String reviewNote;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    @Override
    public int hashCode() {
        return blacklistId != null ? blacklistId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof BlacklistEntry)) {
            return false;
        }
        BlacklistEntry other = (BlacklistEntry) object;
        return !((this.blacklistId == null && other.blacklistId != null)
                || (this.blacklistId != null && !this.blacklistId.equals(other.blacklistId)));
    }

    @Override
    public String toString() {
        return "dto.BlacklistEntry[ blacklistId=" + blacklistId + " ]";
    }
}
