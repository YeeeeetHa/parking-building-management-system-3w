package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.math.BigDecimal;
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
 * Unified financial ledger entry (CHARGE, REFUND, FINE_ADJUSTMENT).
 * Maps to the {@code payment} table.
 */
@Entity
@Table(name = "payment")
@Getter
@Setter
@NoArgsConstructor
public class Payment implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "payment_id")
    private Integer paymentId;

    // Exclusive-arc transaction targets (exactly one anchor is non-null)
    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = true)
    private Ticket ticket;

    @JoinColumn(name = "pass_renewal_id", referencedColumnName = "renewal_id")
    @ManyToOne(optional = true)
    private MonthlyPassRenewal passRenewal;

    @JoinColumn(name = "overstay_debt_id", referencedColumnName = "overstay_debt_id")
    @ManyToOne(optional = true)
    private OverstayDebt overstayDebt;

    @JoinColumn(name = "parent_payment_id", referencedColumnName = "payment_id")
    @ManyToOne(optional = true)
    private Payment parentPayment;

    @JoinColumn(name = "exception_id", referencedColumnName = "exception_id")
    @ManyToOne(optional = true)
    private OperationalException exception;

    @JoinColumn(name = "payment_method_id", referencedColumnName = "payment_method_id")
    @ManyToOne(optional = false)
    private Paymentmethod paymentMethodId;

    @JoinColumn(name = "pricing_rule_id", referencedColumnName = "rule_id")
    @ManyToOne(optional = true)
    private Pricingrules pricingRule;

    @Basic(optional = false)
    @Column(name = "revenue_source")
    private String revenueSource;

    @Basic(optional = false)
    @Column(name = "transaction_type")
    private String transactionType = "CHARGE";

    @Column(name = "vnpay_txn_ref")
    private String vnpayTxnRef;

    @Basic(optional = false)
    @Column(name = "base_fee")
    private BigDecimal baseFee = BigDecimal.ZERO;

    @Basic(optional = false)
    @Column(name = "extra_hours_fee")
    private BigDecimal extraHoursFee = BigDecimal.ZERO;

    @Basic(optional = false)
    @Column(name = "peak_surcharge")
    private BigDecimal peakSurcharge = BigDecimal.ZERO;

    @Basic(optional = false)
    @Column(name = "overdue_fee")
    private BigDecimal overdueFee = BigDecimal.ZERO;

    @Basic(optional = false)
    @Column(name = "discount")
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(name = "billed_hours")
    private Integer billedHours;

    @Column(name = "gross_amount", insertable = false, updatable = false)
    private BigDecimal grossAmount;

    @Column(name = "net_amount", insertable = false, updatable = false)
    private BigDecimal netAmount;

    @Column(name = "collected_amount")
    private BigDecimal collectedAmount;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "PENDING";

    @Basic(optional = false)
    @Column(name = "payment_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date paymentTime = new Date();

    @JoinColumn(name = "collected_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff collectedByStaffId;

    @JoinColumn(name = "verified_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff verifiedByStaffId;

    @Column(name = "verification_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date verificationTime;

    @Column(name = "note")
    private String note;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL)
    private List<PaymentStatusLog> paymentStatusLogs;

    @OneToMany(mappedBy = "payment")
    private List<OperationalException> operationalExceptions;

    public Payment(Integer paymentId) {
        this.paymentId = paymentId;
    }

    public BigDecimal getGrossAmount() {
        if (grossAmount != null) {
            return grossAmount;
        }
        return nz(baseFee).add(nz(extraHoursFee)).add(nz(peakSurcharge)).add(nz(overdueFee));
    }

    public BigDecimal getNetAmount() {
        if (netAmount != null) {
            return netAmount;
        }
        BigDecimal total = getGrossAmount().subtract(nz(discount));
        return "REFUND".equalsIgnoreCase(transactionType) ? total.negate() : total;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    @Override
    public int hashCode() {
        return paymentId != null ? paymentId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Payment)) {
            return false;
        }
        Payment other = (Payment) object;
        return !((this.paymentId == null && other.paymentId != null)
                || (this.paymentId != null && !this.paymentId.equals(other.paymentId)));
    }

    @Override
    public String toString() {
        return "dto.Payment[ paymentId=" + paymentId + " ]";
    }
}
