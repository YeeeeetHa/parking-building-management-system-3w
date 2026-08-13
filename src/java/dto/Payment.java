package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a payment transaction entity within the system.
 * Handles payment amounts, discounts, and current status.
 * Maps to the "Payment" database table.
 */
@Entity
@Table(name = "Payment")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Payment.findAll", query = "SELECT p FROM Payment p"),
    @NamedQuery(name = "Payment.findByPaymentId", query = "SELECT p FROM Payment p WHERE p.paymentId = :paymentId"),
    @NamedQuery(name = "Payment.findByAmount", query = "SELECT p FROM Payment p WHERE p.amount = :amount"),
    @NamedQuery(name = "Payment.findByDiscount", query = "SELECT p FROM Payment p WHERE p.discount = :discount"),
    @NamedQuery(name = "Payment.findByFinalAmount", query = "SELECT p FROM Payment p WHERE p.finalAmount = :finalAmount"),
    @NamedQuery(name = "Payment.findByPaymentTime", query = "SELECT p FROM Payment p WHERE p.paymentTime = :paymentTime"),
    @NamedQuery(name = "Payment.findByStatus", query = "SELECT p FROM Payment p WHERE p.status = :status"),
    @NamedQuery(name = "Payment.findByNote", query = "SELECT p FROM Payment p WHERE p.note = :note")})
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

    /**
     * Constructor for creating a Payment instance with a specific ID.
     *
     * @param paymentId Unique identifier of the payment.
     */
    public Payment(Integer paymentId) {
        this.paymentId = paymentId;
    }

    /**
     * Constructor for initializing mandatory fields of the Payment.
     *
     * @param paymentId Unique identifier of the payment.
     * @param amount Base transaction amount.
     * @param discount Applied discount amount.
     * @param finalAmount Final settled amount.
     * @param paymentTime Timestamp of the transaction.
     * @param status Current payment status.
     */
    public Payment(Integer paymentId, BigDecimal amount, BigDecimal discount, BigDecimal finalAmount, Date paymentTime, String status) {
        this.paymentId = paymentId;
        this.amount = amount;
        this.discount = discount;
        this.finalAmount = finalAmount;
        this.paymentTime = paymentTime;
        this.status = status;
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
     * Sets the payment identifier.
     *
     * @param paymentId The new payment ID.
     */
    public void setPaymentId(Integer paymentId) {
        this.paymentId = paymentId;
    }

    /**
     * Retrieves the base payment amount.
     *
     * @return The base amount.
     */
    public BigDecimal getAmount() {
        return amount;
    }

    /**
     * Sets the base payment amount.
     *
     * @param amount The new base amount.
     */
    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    /**
     * Retrieves the discount applied to the payment.
     *
     * @return The discount amount.
     */
    public BigDecimal getDiscount() {
        return discount;
    }

    /**
     * Sets the discount applied to the payment.
     *
     * @param discount The new discount amount.
     */
    public void setDiscount(BigDecimal discount) {
        this.discount = discount;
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
     * Retrieves the payment timestamp.
     *
     * @return The payment time.
     */
    public Date getPaymentTime() {
        return paymentTime;
    }

    /**
     * Sets the payment timestamp.
     *
     * @param paymentTime The new payment time.
     */
    public void setPaymentTime(Date paymentTime) {
        this.paymentTime = paymentTime;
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

    /**
     * Retrieves the list of associated refund exceptions.
     * Excluded from XML serialization to prevent cyclic references.
     *
     * @return The collection of refund exceptions.
     */
    @XmlTransient
    public List<Refundexception> getRefundexceptionList() {
        return refundexceptionList;
    }

    /**
     * Sets the list of associated refund exceptions.
     *
     * @param refundexceptionList The new collection of refund exceptions.
     */
    public void setRefundexceptionList(List<Refundexception> refundexceptionList) {
        this.refundexceptionList = refundexceptionList;
    }

    /**
     * Retrieves the staff member who collected cash.
     *
     * @return The staff entity, or null.
     */
    public Staff getCollectedByStaffId() {
        return collectedByStaffId;
    }

    public void setCollectedByStaffId(Staff collectedByStaffId) {
        this.collectedByStaffId = collectedByStaffId;
    }

    /**
     * Retrieves the staff member who verified the payment.
     *
     * @return The staff entity, or null.
     */
    public Staff getVerifiedByStaffId() {
        return verifiedByStaffId;
    }

    public void setVerifiedByStaffId(Staff verifiedByStaffId) {
        this.verifiedByStaffId = verifiedByStaffId;
    }

    /**
     * Retrieves the verification timestamp.
     *
     * @return The verification time, or null.
     */
    public Date getVerificationTime() {
        return verificationTime;
    }

    public void setVerificationTime(Date verificationTime) {
        this.verificationTime = verificationTime;
    }

    /**
     * Retrieves the actual cash amount collected.
     *
     * @return The collected amount, or null.
     */
    public BigDecimal getCollectedAmount() {
        return collectedAmount;
    }

    public void setCollectedAmount(BigDecimal collectedAmount) {
        this.collectedAmount = collectedAmount;
    }

    public String getRevenueSource() { return revenueSource; }
    public void setRevenueSource(String revenueSource) { this.revenueSource = revenueSource; }
    public Integer getPricingRuleId() { return pricingRuleId; }
    public void setPricingRuleId(Integer pricingRuleId) { this.pricingRuleId = pricingRuleId; }
    public Integer getRateRevision() { return rateRevision; }
    public void setRateRevision(Integer rateRevision) { this.rateRevision = rateRevision; }
    public BigDecimal getSnapshotFirstHourPrice() { return snapshotFirstHourPrice; }
    public void setSnapshotFirstHourPrice(BigDecimal value) { this.snapshotFirstHourPrice = value; }
    public BigDecimal getSnapshotNextHourPrice() { return snapshotNextHourPrice; }
    public void setSnapshotNextHourPrice(BigDecimal value) { this.snapshotNextHourPrice = value; }
    public BigDecimal getSnapshotMaxDailyPrice() { return snapshotMaxDailyPrice; }
    public void setSnapshotMaxDailyPrice(BigDecimal value) { this.snapshotMaxDailyPrice = value; }
    public Integer getSnapshotRoundingMinutes() { return snapshotRoundingMinutes; }
    public void setSnapshotRoundingMinutes(Integer value) { this.snapshotRoundingMinutes = value; }
    public Date getPriceSnapshotAt() { return priceSnapshotAt; }
    public void setPriceSnapshotAt(Date value) { this.priceSnapshotAt = value; }
    public BigDecimal getBaseFee() { return baseFee; }
    public void setBaseFee(BigDecimal value) { this.baseFee = value; }
    public BigDecimal getExtraHoursFee() { return extraHoursFee; }
    public void setExtraHoursFee(BigDecimal value) { this.extraHoursFee = value; }
    public BigDecimal getPeakSurcharge() { return peakSurcharge; }
    public void setPeakSurcharge(BigDecimal value) { this.peakSurcharge = value; }
    public BigDecimal getOverdueFee() { return overdueFee; }
    public void setOverdueFee(BigDecimal value) { this.overdueFee = value; }
    public Integer getBilledHours() { return billedHours; }
    public void setBilledHours(Integer value) { this.billedHours = value; }

    /**
     * Retrieves the immutable status history for this payment.
     */
    @XmlTransient
    public List<PaymentStatusHistory> getPaymentStatusHistoryList() {
        if (paymentStatusHistoryList == null) {
            paymentStatusHistoryList = new ArrayList<>();
        }
        return paymentStatusHistoryList;
    }

    public void setPaymentStatusHistoryList(List<PaymentStatusHistory> paymentStatusHistoryList) {
        this.paymentStatusHistoryList = paymentStatusHistoryList;
    }

    /**
     * Retrieves the immutable override audit for this payment.
     */
    @XmlTransient
    public List<PaymentStatusOverride> getPaymentStatusOverrideList() {
        if (paymentStatusOverrideList == null) {
            paymentStatusOverrideList = new ArrayList<>();
        }
        return paymentStatusOverrideList;
    }

    public void setPaymentStatusOverrideList(List<PaymentStatusOverride> paymentStatusOverrideList) {
        this.paymentStatusOverrideList = paymentStatusOverrideList;
    }

    /**
     * Retrieves the associated payment method.
     *
     * @return The payment method entity.
     */
    public Paymentmethod getPaymentMethodId() {
        return paymentMethodId;
    }

    /**
     * Sets the associated payment method.
     *
     * @param paymentMethodId The new payment method entity.
     */
    public void setPaymentMethodId(Paymentmethod paymentMethodId) {
        this.paymentMethodId = paymentMethodId;
    }

    /**
     * Retrieves the associated ticket.
     *
     * @return The ticket entity.
     */
    public Ticket getTicketId() {
        return ticketId;
    }

    /**
     * Sets the associated ticket.
     *
     * @param ticketId The new ticket entity.
     */
    public void setTicketId(Ticket ticketId) {
        this.ticketId = ticketId;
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
