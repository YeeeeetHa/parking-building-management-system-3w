package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.math.BigDecimal;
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
 * Unified immutable audit log of payment status transitions and manual overrides.
 * Maps to the {@code payment_status_log} table.
 */
@Entity
@Table(name = "payment_status_log")
@Getter
@Setter
@NoArgsConstructor
public class PaymentStatusLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "log_id")
    private Integer logId;

    @JoinColumn(name = "payment_id", referencedColumnName = "payment_id")
    @ManyToOne(optional = false)
    private Payment payment;

    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff staff;

    @Basic(optional = false)
    @Column(name = "change_type")
    private String changeType = "TRANSITION"; // TRANSITION | OVERRIDE

    @Basic(optional = false)
    @Column(name = "previous_status")
    private String previousStatus;

    @Basic(optional = false)
    @Column(name = "new_status")
    private String newStatus;

    @Column(name = "amount_snapshot")
    private BigDecimal amountSnapshot;

    @Column(name = "reason")
    private String reason;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    public PaymentStatusLog(Payment payment, Staff staff, String changeType,
            String previousStatus, String newStatus, BigDecimal amountSnapshot, String reason) {
        this.payment = payment;
        this.staff = staff;
        this.changeType = changeType != null ? changeType : "TRANSITION";
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.amountSnapshot = amountSnapshot;
        this.reason = reason;
        this.createdAt = new Date();
    }

    @Override
    public int hashCode() {
        return logId != null ? logId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof PaymentStatusLog)) {
            return false;
        }
        PaymentStatusLog other = (PaymentStatusLog) object;
        return !((this.logId == null && other.logId != null)
                || (this.logId != null && !this.logId.equals(other.logId)));
    }

    @Override
    public String toString() {
        return "dto.PaymentStatusLog[ logId=" + logId + " ]";
    }
}
