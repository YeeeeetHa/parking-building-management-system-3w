package dto;

import java.io.Serializable;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a payment method entity within the system.
 * Dictates available payment options.
 * Maps to the "Payment_method" database table.
 */
@Entity
@Table(name = "Payment_method")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Paymentmethod.findAll", query = "SELECT p FROM Paymentmethod p"),
    @NamedQuery(name = "Paymentmethod.findByPaymentMethodId", query = "SELECT p FROM Paymentmethod p WHERE p.paymentMethodId = :paymentMethodId"),
    @NamedQuery(name = "Paymentmethod.findByMethodName", query = "SELECT p FROM Paymentmethod p WHERE p.methodName = :methodName"),
    @NamedQuery(name = "Paymentmethod.findByIsActive", query = "SELECT p FROM Paymentmethod p WHERE p.isActive = :isActive")})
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

    /**
     * Constructor for initializing mandatory fields of the Paymentmethod.
     *
     * @param paymentMethodId Unique identifier of the payment method.
     * @param methodName Name of the payment method.
     * @param isActive Activation status of the method.
     */
    public Paymentmethod(Integer paymentMethodId, String methodName, boolean isActive) {
        this.paymentMethodId = paymentMethodId;
        this.methodName = methodName;
        this.isActive = isActive;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the payment method identifier.
     *
     * @return The payment method ID.
     */
    public Integer getPaymentMethodId() {
        return paymentMethodId;
    }

    /**
     * Sets the payment method identifier.
     *
     * @param paymentMethodId The new payment method ID.
     */
    public void setPaymentMethodId(Integer paymentMethodId) {
        this.paymentMethodId = paymentMethodId;
    }

    /**
     * Retrieves the payment method name.
     *
     * @return The method name.
     */
    public String getMethodName() {
        return methodName;
    }

    /**
     * Sets the payment method name.
     *
     * @param methodName The new method name.
     */
    public void setMethodName(String methodName) {
        this.methodName = methodName;
    }

    /**
     * Retrieves the activation status.
     *
     * @return True if active, false otherwise.
     */
    public boolean getIsActive() {
        return isActive;
    }

    /**
     * Sets the activation status.
     *
     * @param isActive The new activation status.
     */
    public void setIsActive(boolean isActive) {
        this.isActive = isActive;
    }

    /**
     * Retrieves the list of associated payments.
     * Excluded from XML serialization to prevent cyclic references.
     *
     * @return The collection of payments.
     */
    @XmlTransient
    public List<Payment> getPaymentList() {
        return paymentList;
    }

    /**
     * Sets the list of associated payments.
     *
     * @param paymentList The new collection of payments.
     */
    public void setPaymentList(List<Payment> paymentList) {
        this.paymentList = paymentList;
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
