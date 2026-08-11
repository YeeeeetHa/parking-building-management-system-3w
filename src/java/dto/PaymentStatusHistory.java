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
 * Immutable audit trail recording every payment status transition.
 * Each row captures who changed the status, when, from what to what,
 * and the payment amount at that point in time.
 *
 * <p>Maps to the "Payment_status_history" database table.</p>
 */
@Entity
@Table(name = "Payment_status_history")
@XmlRootElement
public class PaymentStatusHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Integer historyId;

    @JoinColumn(name = "payment_id", referencedColumnName = "payment_id")
    @ManyToOne(optional = false)
    private Payment paymentId;

    @Basic(optional = false)
    @Column(name = "previous_status")
    private String previousStatus;

    @Basic(optional = false)
    @Column(name = "new_status")
    private String newStatus;

    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff staffId;

    @Basic(optional = false)
    @Column(name = "amount")
    private java.math.BigDecimal amount;

    @Column(name = "note")
    private String note;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    public PaymentStatusHistory() {
    }

    public PaymentStatusHistory(Payment paymentId, String previousStatus, String newStatus,
            Staff staffId, java.math.BigDecimal amount, String note) {
        this.paymentId = paymentId;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.staffId = staffId;
        this.amount = amount;
        this.note = note;
        this.createdAt = new Date();
    }

    // ── Getters and Setters ──────────────────────────

    public Integer getHistoryId() { return historyId; }
    public void setHistoryId(Integer historyId) { this.historyId = historyId; }

    public Payment getPaymentId() { return paymentId; }
    public void setPaymentId(Payment paymentId) { this.paymentId = paymentId; }

    public String getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(String previousStatus) { this.previousStatus = previousStatus; }

    public String getNewStatus() { return newStatus; }
    public void setNewStatus(String newStatus) { this.newStatus = newStatus; }

    public Staff getStaffId() { return staffId; }
    public void setStaffId(Staff staffId) { this.staffId = staffId; }

    public java.math.BigDecimal getAmount() { return amount; }
    public void setAmount(java.math.BigDecimal amount) { this.amount = amount; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (historyId != null ? historyId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof PaymentStatusHistory)) return false;
        PaymentStatusHistory other = (PaymentStatusHistory) object;
        return (this.historyId != null || other.historyId == null)
                && (this.historyId == null || this.historyId.equals(other.historyId));
    }

    @Override
    public String toString() {
        return "dto.PaymentStatusHistory[ historyId=" + historyId + " ]";
    }
}
