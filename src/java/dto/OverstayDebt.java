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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/** Tracks an overstay fee that was not settled at checkout. */
@Entity
@Table(name = "Overstay_debt")
@NamedQueries({
    @NamedQuery(name = "OverstayDebt.findExpired",
            query = "SELECT d FROM OverstayDebt d WHERE d.status = 'PENDING' AND d.dueAt < :asOf ORDER BY d.dueAt, d.overstayDebtId"),
    @NamedQuery(name = "OverstayDebt.findByTxnRef",
            query = "SELECT d FROM OverstayDebt d WHERE d.vnpayTxnRef = :txnRef"),
    @NamedQuery(name = "OverstayDebt.findOutstandingByCustomer",
            query = "SELECT d FROM OverstayDebt d WHERE d.customerId = :customerId AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED') ORDER BY d.dueAt, d.overstayDebtId")
})
@Getter
@Setter
@NoArgsConstructor
public class OverstayDebt implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "overstay_debt_id")
    private Integer overstayDebtId;

    @Basic(optional = false)
    @Column(name = "booking_id")
    private Integer bookingId;

    @Column(name = "ticket_id")
    private Integer ticketId;

    @Column(name = "customer_id")
    private Integer customerId;

    @Basic(optional = false)
    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "customer_email")
    private String customerEmail;

    @Basic(optional = false)
    @Column(name = "license_plate")
    private String licensePlate;

    @Basic(optional = false)
    @Column(name = "amount")
    private BigDecimal amount;

    @Basic(optional = false)
    @Column(name = "due_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dueAt;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "PENDING";

    @Column(name = "vnpay_txn_ref")
    private String vnpayTxnRef;

    @Column(name = "blacklist_id")
    private Integer blacklistId;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "paid_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date paidAt;

    public OverstayDebt(Integer overstayDebtId) {
        this.overstayDebtId = overstayDebtId;
    }

    @Override
    public int hashCode() {
        return overstayDebtId == null ? 0 : overstayDebtId.hashCode();
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof OverstayDebt)) return false;
        OverstayDebt other = (OverstayDebt) object;
        return (overstayDebtId != null || other.overstayDebtId == null)
                && (overstayDebtId == null || overstayDebtId.equals(other.overstayDebtId));
    }

    @Override
    public String toString() {
        return "dto.OverstayDebt[ overstayDebtId=" + overstayDebtId + " ]";
    }
}
