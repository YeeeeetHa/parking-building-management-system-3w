package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Represents adjustments to the calculated revenue.
 * Tracks corrections, discounts, or additions linked to specific payments and exceptions.
 * Maps to the "Revenue_adjustment" database table.
 */
@Entity
@Table(name = "Revenue_adjustment")
public class Revenueadjustment implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the revenue adjustment.
     * Maps to the "adjustment_id" column.
     */
    @Id
    @javax.persistence.GeneratedValue(strategy = javax.persistence.GenerationType.IDENTITY)
    @Column(name = "adjustment_id")
    private Long adjustmentId;

    /**
     * Identifier of the related refund exception.
     * Maps to the "exception_id" column.
     */
    @Basic(optional = false)
    @Column(name = "exception_id")
    private int exceptionId;

    /**
     * Identifier of the related booking.
     * Maps to the "booking_id" column.
     */
    @Column(name = "booking_id")
    private Integer bookingId;

    /**
     * Identifier of the related payment.
     * Maps to the "payment_id" column.
     */
    @Column(name = "payment_id")
    private Integer paymentId;

    /**
     * Nature of the adjustment (e.g., Credit, Debit).
     * Maps to the "adjustment_type" column.
     */
    @Basic(optional = false)
    @Column(name = "adjustment_type")
    private String adjustmentType;

    /**
     * Monetary value of the adjustment.
     * Maps to the "amount" column.
     */
    @Basic(optional = false)
    @Column(name = "amount")
    private BigDecimal amount;

    /**
     * Current status of the adjustment process.
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * External reference or tracking string.
     * Maps to the "reference" column.
     */
    @Column(name = "reference")
    private String reference;

    /**
     * Creation timestamp of the adjustment record.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Last modification timestamp of the adjustment record.
     * Maps to the "updated_at" column.
     */
    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Default constructor for creating an empty Revenueadjustment instance.
     */
    public Revenueadjustment() {
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Sets the linked exception identifier.
     *
     * @param exceptionId The new exception ID.
     */
    public void setExceptionId(int exceptionId) {
        this.exceptionId = exceptionId;
    }

    /**
     * Sets the linked booking identifier.
     *
     * @param bookingId The new booking ID.
     */
    public void setBookingId(Integer bookingId) {
        this.bookingId = bookingId;
    }

    /**
     * Sets the linked payment identifier.
     *
     * @param paymentId The new payment ID.
     */
    public void setPaymentId(Integer paymentId) {
        this.paymentId = paymentId;
    }

    /**
     * Sets the type of adjustment.
     *
     * @param adjustmentType The new adjustment type.
     */
    public void setAdjustmentType(String adjustmentType) {
        this.adjustmentType = adjustmentType;
    }

    /**
     * Sets the monetary amount of the adjustment.
     *
     * @param amount The new amount.
     */
    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    /**
     * Sets the current processing status.
     *
     * @param status The new status string.
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * Sets the external reference string.
     *
     * @param reference The new reference string.
     */
    public void setReference(String reference) {
        this.reference = reference;
    }

    /**
     * Sets the creation timestamp.
     *
     * @param createdAt The new creation date.
     */
    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Sets the last modification timestamp.
     *
     * @param updatedAt The new update date.
     */
    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt;
    }

    /* ── Overrides ──────────────────────────────────── */

    /**
     * Calculates the hash code based on the adjustment ID.
     *
     * @return The computed hash code.
     */
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (adjustmentId != null ? adjustmentId.hashCode() : 0);
        return hash;
    }

    /**
     * Compares this instance with another object for equality based on the adjustment ID.
     *
     * @param object The object to compare against.
     * @return True if both objects represent the same database row, false otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Revenueadjustment)) {
            return false;
        }
        Revenueadjustment other = (Revenueadjustment) object;
        if ((this.adjustmentId == null && other.adjustmentId != null) || (this.adjustmentId != null && !this.adjustmentId.equals(other.adjustmentId))) {
            return false;
        }
        return true;
    }

    /**
     * Returns a string representation of the revenue adjustment entry.
     *
     * @return A formatted string containing the adjustment ID.
     */
    @Override
    public String toString() {
        return "dto.Revenueadjustment[ adjustmentId=" + adjustmentId + " ]";
    }
}
