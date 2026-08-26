package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents adjustments to the calculated revenue.
 * Tracks corrections, discounts, or additions linked to specific payments and exceptions.
 * Maps to the "Revenue_adjustment" database table.
 */
@Entity
@Table(name = "Revenue_adjustment")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Revenueadjustment.findAll", query = "SELECT r FROM Revenueadjustment r"),
    @NamedQuery(name = "Revenueadjustment.findByAdjustmentId", query = "SELECT r FROM Revenueadjustment r WHERE r.adjustmentId = :adjustmentId"),
    @NamedQuery(name = "Revenueadjustment.findByExceptionId", query = "SELECT r FROM Revenueadjustment r WHERE r.exceptionId = :exceptionId"),
    @NamedQuery(name = "Revenueadjustment.findByBookingId", query = "SELECT r FROM Revenueadjustment r WHERE r.bookingId = :bookingId"),
    @NamedQuery(name = "Revenueadjustment.findByPaymentId", query = "SELECT r FROM Revenueadjustment r WHERE r.paymentId = :paymentId"),
    @NamedQuery(name = "Revenueadjustment.findByAdjustmentType", query = "SELECT r FROM Revenueadjustment r WHERE r.adjustmentType = :adjustmentType"),
    @NamedQuery(name = "Revenueadjustment.findByAmount", query = "SELECT r FROM Revenueadjustment r WHERE r.amount = :amount"),
    @NamedQuery(name = "Revenueadjustment.findByStatus", query = "SELECT r FROM Revenueadjustment r WHERE r.status = :status"),
    @NamedQuery(name = "Revenueadjustment.findByReference", query = "SELECT r FROM Revenueadjustment r WHERE r.reference = :reference"),
    @NamedQuery(name = "Revenueadjustment.findByCreatedAt", query = "SELECT r FROM Revenueadjustment r WHERE r.createdAt = :createdAt"),
    @NamedQuery(name = "Revenueadjustment.findByUpdatedAt", query = "SELECT r FROM Revenueadjustment r WHERE r.updatedAt = :updatedAt")})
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

    /**
     * Constructor for creating a Revenueadjustment instance with a specific ID.
     *
     * @param adjustmentId Unique identifier of the adjustment.
     */
    public Revenueadjustment(Long adjustmentId) {
        this.adjustmentId = adjustmentId;
    }

    /**
     * Constructor for initializing mandatory fields of the Revenueadjustment.
     *
     * @param adjustmentId Unique identifier.
     * @param exceptionId Linked exception ID.
     * @param adjustmentType Type of adjustment.
     * @param amount Monetary amount.
     * @param status Current status.
     * @param createdAt Creation timestamp.
     * @param updatedAt Modification timestamp.
     */
    public Revenueadjustment(Long adjustmentId, int exceptionId, String adjustmentType, BigDecimal amount, String status, Date createdAt, Date updatedAt) {
        this.adjustmentId = adjustmentId;
        this.exceptionId = exceptionId;
        this.adjustmentType = adjustmentType;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the adjustment identifier.
     *
     * @return The adjustment ID.
     */
    public Long getAdjustmentId() {
        return adjustmentId;
    }

    /**
     * Sets the adjustment identifier.
     *
     * @param adjustmentId The new adjustment ID.
     */
    public void setAdjustmentId(Long adjustmentId) {
        this.adjustmentId = adjustmentId;
    }

    /**
     * Retrieves the linked exception identifier.
     *
     * @return The exception ID.
     */
    public int getExceptionId() {
        return exceptionId;
    }

    /**
     * Sets the linked exception identifier.
     *
     * @param exceptionId The new exception ID.
     */
    public void setExceptionId(int exceptionId) {
        this.exceptionId = exceptionId;
    }

    /**
     * Retrieves the linked booking identifier.
     *
     * @return The booking ID.
     */
    public Integer getBookingId() {
        return bookingId;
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
     * Retrieves the linked payment identifier.
     *
     * @return The payment ID.
     */
    public Integer getPaymentId() {
        return paymentId;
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
     * Retrieves the type of adjustment.
     *
     * @return The adjustment type.
     */
    public String getAdjustmentType() {
        return adjustmentType;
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
     * Retrieves the monetary amount of the adjustment.
     *
     * @return The amount.
     */
    public BigDecimal getAmount() {
        return amount;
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
     * Retrieves the current processing status.
     *
     * @return The status string.
     */
    public String getStatus() {
        return status;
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
     * Retrieves the external reference string.
     *
     * @return The reference string.
     */
    public String getReference() {
        return reference;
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
     * Retrieves the creation timestamp.
     *
     * @return The creation date.
     */
    public Date getCreatedAt() {
        return createdAt;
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
     * Retrieves the last modification timestamp.
     *
     * @return The update date.
     */
    public Date getUpdatedAt() {
        return updatedAt;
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
