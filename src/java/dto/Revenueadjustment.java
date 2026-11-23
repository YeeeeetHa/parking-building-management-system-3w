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
@Getter
@Setter
@NoArgsConstructor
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
