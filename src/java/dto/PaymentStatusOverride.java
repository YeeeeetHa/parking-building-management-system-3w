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
 * Immutable audit trail recording every payment status override.
 * Only Manager and Admin roles may override a payment status.
 * Every override requires a mandatory reason and is fully auditable.
 *
 * <p>Maps to the "Payment_status_override" database table.</p>
 */
@Entity
@Table(name = "Payment_status_override")
@XmlRootElement
public class PaymentStatusOverride implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "override_id")
    private Integer overrideId;

    @JoinColumn(name = "payment_id", referencedColumnName = "payment_id")
    @ManyToOne(optional = false)
    private Payment paymentId;

    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff staffId;

    @Basic(optional = false)
    @Column(name = "previous_status")
    private String previousStatus;

    @Basic(optional = false)
    @Column(name = "new_status")
    private String newStatus;

    @Basic(optional = false)
    @Column(name = "override_reason")
    private String overrideReason;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    public PaymentStatusOverride() {
    }

    public PaymentStatusOverride(Payment paymentId, Staff staffId, String previousStatus,
            String newStatus, String overrideReason) {
        this.paymentId = paymentId;
        this.staffId = staffId;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.overrideReason = overrideReason;
        this.createdAt = new Date();
    }

    // ── Getters and Setters ──────────────────────────

    public Integer getOverrideId() { return overrideId; }
    public void setOverrideId(Integer overrideId) { this.overrideId = overrideId; }

    public Payment getPaymentId() { return paymentId; }
    public void setPaymentId(Payment paymentId) { this.paymentId = paymentId; }

    public Staff getStaffId() { return staffId; }
    public void setStaffId(Staff staffId) { this.staffId = staffId; }

    public String getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(String previousStatus) { this.previousStatus = previousStatus; }

    public String getNewStatus() { return newStatus; }
    public void setNewStatus(String newStatus) { this.newStatus = newStatus; }

    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (overrideId != null ? overrideId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof PaymentStatusOverride)) return false;
        PaymentStatusOverride other = (PaymentStatusOverride) object;
        return (this.overrideId != null || other.overrideId == null)
                && (this.overrideId == null || this.overrideId.equals(other.overrideId));
    }

    @Override
    public String toString() {
        return "dto.PaymentStatusOverride[ overrideId=" + overrideId + " ]";
    }
}
