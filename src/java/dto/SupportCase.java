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
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Unified customer support case entity representing both FEEDBACK and ISSUE submissions.
 * Maps to the {@code support_case} table.
 */
@Entity
@Table(name = "support_case")
@Getter
@Setter
@NoArgsConstructor
public class SupportCase implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "case_id")
    private Integer caseId;

    @Basic(optional = false)
    @Column(name = "case_category")
    private String caseCategory; // FEEDBACK | ISSUE

    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer customer;

    @Column(name = "guest_name")
    private String guestName;

    @Column(name = "guest_email")
    private String guestEmail;

    @Column(name = "guest_plate")
    private String guestPlate;

    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    @JoinColumn(name = "pass_id", referencedColumnName = "pass_id")
    @ManyToOne(optional = true)
    private MonthlyPass pass;

    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = true)
    private Ticket ticket;

    @Basic(optional = false)
    @Column(name = "case_type")
    private String caseType;

    @Basic(optional = false)
    @Column(name = "content")
    private String content;

    @Basic(optional = false)
    @Column(name = "priority")
    private String priority = "MEDIUM";

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "OPEN";

    @Column(name = "staff_response")
    private String staffResponse;

    @Column(name = "staff_note")
    private String staffNote;

    @Column(name = "staff_action")
    private String staffAction;

    @JoinColumn(name = "handled_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff handledByStaff;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    @Column(name = "resolved_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date resolvedAt;

    @OneToMany(mappedBy = "supportCase", cascade = CascadeType.ALL)
    private List<CaseAttachment> attachments;

    public String getCustomerDisplayName() {
        return customer != null && customer.getName() != null ? customer.getName() : guestName;
    }

    public String getCustomerDisplayEmail() {
        return customer != null && customer.getEmail() != null ? customer.getEmail() : guestEmail;
    }

    @Override
    public int hashCode() {
        return caseId != null ? caseId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof SupportCase)) {
            return false;
        }
        SupportCase other = (SupportCase) object;
        return !((this.caseId == null && other.caseId != null)
                || (this.caseId != null && !this.caseId.equals(other.caseId)));
    }

    @Override
    public String toString() {
        return "dto.SupportCase[ caseId=" + caseId + " ]";
    }
}
