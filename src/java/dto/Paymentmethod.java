package dto;

import java.io.Serializable;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;

/**
 * Represents a payment method entity within the system.
 * Dictates available payment options.
 * Maps to the "Payment_method" database table.
 */
@Entity
@Table(name = "Payment_method")
public class Paymentmethod implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the payment method.
     * Maps to the "payment_method_id" column.
     */
    @Id
    @Basic(optional = false)
    @Column(name = "payment_method_id")
    private Integer paymentMethodId;

    /**
     * Name of the payment method.
     * Maps to the "method_name" column.
     */
    @Basic(optional = false)
    @Column(name = "method_name")
    private String methodName;

    /**
     * Status determining if the method is currently active.
     * Maps to the "is_active" column.
     */
    @Basic(optional = false)
    @Column(name = "is_active")
    private boolean isActive;

    /**
     * List of payments utilizing this method.
     * Mapped by the "paymentMethodId" field in the Payment entity.
     */
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "paymentMethodId")
    private List<Payment> paymentList;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Default constructor for creating an empty Paymentmethod instance.
     */
    public Paymentmethod() {
    }

    /**
     * Constructor for creating a Paymentmethod instance with a specific ID.
     *
     * @param paymentMethodId Unique identifier of the payment method.
     */
    public Paymentmethod(Integer paymentMethodId) {
        this.paymentMethodId = paymentMethodId;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the payment method name.
     *
     * @return The method name.
     */
    public String getMethodName() {
        return methodName;
    }

    /* ── Overrides ──────────────────────────────────── */

    /**
     * Calculates the hash code based on the payment method ID.
     *
     * @return The computed hash code.
     */
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (paymentMethodId != null ? paymentMethodId.hashCode() : 0);
        return hash;
    }

    /**
     * Compares this instance with another object for equality based on the payment method ID.
     *
     * @param object The object to compare against.
     * @return True if both objects represent the same database row, false otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Paymentmethod)) {
            return false;
        }
        Paymentmethod other = (Paymentmethod) object;
        if ((this.paymentMethodId == null && other.paymentMethodId != null) || (this.paymentMethodId != null && !this.paymentMethodId.equals(other.paymentMethodId))) {
            return false;
        }
        return true;
    }

    /**
     * Returns a string representation of the payment method entry.
     *
     * @return A formatted string containing the payment method ID.
     */
    @Override
    public String toString() {
        return "dto.Paymentmethod[ paymentMethodId=" + paymentMethodId + " ]";
    }
}
