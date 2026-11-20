package dto;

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
import javax.persistence.OneToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Represents a payment transaction entity within the system.
 * Handles payment amounts, discounts, and current status.
 * Maps to the "Payment" database table.
 */
@Entity
@Table(name = "Payment")
public class Payment implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the payment.
     * Maps to the "payment_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "payment_id")
    private Integer paymentId;

    /**
     * Base amount of the payment transaction.
     * Maps to the "amount" column.
     */
    @Basic(optional = false)
    @Column(name = "amount")
    private BigDecimal amount;

    /**
     * Discount applied to the payment.
     * Maps to the "discount" column.
     */
    @Basic(optional = false)
    @Column(name = "discount")
    private BigDecimal discount;

    /**
     * Final calculated amount for the payment.
     * Maps to the "final_amount" column.
     */
    @Basic(optional = false)
    @Column(name = "final_amount")
    private BigDecimal finalAmount;

    /**
     * Timestamp indicating when the payment occurred.
     * Maps to the "payment_time" column.
     */
    @Basic(optional = false)
    @Column(name = "payment_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date paymentTime;

    /**
     * Current status of the payment.
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * Additional notes regarding the payment.
     * Maps to the "note" column.
     */
    @Column(name = "note")
    private String note;

    /**
     * Staff member who collected cash for this payment.
     * Maps to the "collected_by_staff_id" foreign key column.
     */
    @JoinColumn(name = "collected_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff collectedByStaffId;

    /**
     * Staff member who verified/confirmed this payment.
     * Maps to the "verified_by_staff_id" foreign key column.
     */
    @JoinColumn(name = "verified_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff verifiedByStaffId;

    /**
     * Timestamp when the payment was verified.
     * Maps to the "verification_time" column.
     */
    @Column(name = "verification_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date verificationTime;

    /**
     * Actual amount of cash collected (may differ from final_amount).
     * Maps to the "collected_amount" column.
     */
    @Column(name = "collected_amount")
    private BigDecimal collectedAmount;

    /** Stable finance category used by dashboards and handoff reports. */
    @Basic(optional = false)
    @Column(name = "revenue_source")
    private String revenueSource;

    /** Immutable rate-plan identity and values captured at booking confirmation. */
    @Column(name = "pricing_rule_id")
    private Integer pricingRuleId;

    @Column(name = "rate_revision")
    private Integer rateRevision;

    @Column(name = "snapshot_first_hour_price")
    private BigDecimal snapshotFirstHourPrice;

    @Column(name = "snapshot_next_hour_price")
    private BigDecimal snapshotNextHourPrice;

    @Column(name = "snapshot_max_daily_price")
    private BigDecimal snapshotMaxDailyPrice;

    @Column(name = "snapshot_rounding_minutes")
    private Integer snapshotRoundingMinutes;

    @Column(name = "price_snapshot_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date priceSnapshotAt;

    /** Stored fee breakdown; final_amount is the authoritative settled total. */
    @Basic(optional = false)
    @Column(name = "base_fee")
    private BigDecimal baseFee;

    @Basic(optional = false)
    @Column(name = "extra_hours_fee")
    private BigDecimal extraHoursFee;

    @Basic(optional = false)
    @Column(name = "peak_surcharge")
    private BigDecimal peakSurcharge;

    @Basic(optional = false)
    @Column(name = "overdue_fee")
    private BigDecimal overdueFee;

    @Column(name = "billed_hours")
    private Integer billedHours;

    /**
     * Immutable audit trail of all status transitions for this payment.
     */
    @OneToMany(mappedBy = "paymentId", cascade = CascadeType.ALL)
    private List<PaymentStatusHistory> paymentStatusHistoryList;

    /**
     * Immutable audit trail of all status overrides for this payment.
     */
    @OneToMany(mappedBy = "paymentId", cascade = CascadeType.ALL)
    private List<PaymentStatusOverride> paymentStatusOverrideList;

    /**
     * List of refund exceptions linked to this payment.
     * Mapped by the "paymentId" field in the Refundexception entity.
     */
    @OneToMany(mappedBy = "paymentId")
    private List<Refundexception> refundexceptionList;

    /**
     * Payment method used for the transaction.
     * Maps to the "payment_method_id" foreign key column.
     */
    @JoinColumn(name = "payment_method_id", referencedColumnName = "payment_method_id")
    @ManyToOne(optional = false)
    private Paymentmethod paymentMethodId;

    /**
     * Associated ticket for this payment.
     * Maps to the "ticket_id" foreign key column.
     */
    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @OneToOne(optional = false)
    private Ticket ticketId;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Default constructor for creating an empty Payment instance.
     */
    public Payment() {
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the payment identifier.
     *
     * @return The payment ID.
     */
    public Integer getPaymentId() {
        return paymentId;
    }

    /**
     * Retrieves the final calculated payment amount.
     *
     * @return The final amount.
     */
    public BigDecimal getFinalAmount() {
        return finalAmount;
    }

    /**
     * Sets the final calculated payment amount.
     *
     * @param finalAmount The new final amount.
     */
    public void setFinalAmount(BigDecimal finalAmount) {
        this.finalAmount = finalAmount;
    }

    /**
     * Retrieves the payment status.
     *
     * @return The payment status.
     */
    public String getStatus() {
        return status;
    }

    /**
     * Sets the payment status.
     *
     * @param status The new payment status.
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * Retrieves the payment note.
     *
     * @return The payment note.
     */
    public String getNote() {
        return note;
    }

    /**
     * Sets the payment note.
     *
     * @param note The new payment note.
     */
    public void setNote(String note) {
        this.note = note;
    }

    public void setCollectedByStaffId(Staff collectedByStaffId) {
        this.collectedByStaffId = collectedByStaffId;
    }

    public void setVerifiedByStaffId(Staff verifiedByStaffId) {
        this.verifiedByStaffId = verifiedByStaffId;
    }

    public void setVerificationTime(Date verificationTime) {
        this.verificationTime = verificationTime;
    }

    public void setCollectedAmount(BigDecimal collectedAmount) {
        this.collectedAmount = collectedAmount;
    }

    /* ── Overrides ──────────────────────────────────── */

    /**
     * Calculates the hash code based on the payment ID.
     *
     * @return The computed hash code.
     */
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (paymentId != null ? paymentId.hashCode() : 0);
        return hash;
    }

    /**
     * Compares this instance with another object for equality based on the payment ID.
     *
     * @param object The object to compare against.
     * @return True if both objects represent the same database row, false otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Payment)) {
            return false;
        }
        Payment other = (Payment) object;
        if ((this.paymentId == null && other.paymentId != null) || (this.paymentId != null && !this.paymentId.equals(other.paymentId))) {
            return false;
        }
        return true;
    }

    /**
     * Returns a string representation of the payment entry.
     *
     * @return A formatted string containing the payment ID.
     */
    @Override
    public String toString() {
        return "dto.Payment[ paymentId=" + paymentId + " ]";
    }
}
