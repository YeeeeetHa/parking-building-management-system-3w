package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;

/**
 * Represents a payment method entity within the system.
 * Maps to the {@code payment_method} table.
 */
@Entity
@Table(name = "payment_method")
@Getter
@Setter
@NoArgsConstructor
public class Paymentmethod implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "payment_method_id")
    private Integer paymentMethodId;

    @Basic(optional = false)
    @Column(name = "method_name")
    private String methodName;

    @Basic(optional = false)
    @Column(name = "is_active")
    private boolean isActive = true;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "paymentMethodId")
    private List<Payment> paymentList;

    public Paymentmethod(Integer paymentMethodId) {
        this.paymentMethodId = paymentMethodId;
    }

    @Override
    public int hashCode() {
        return paymentMethodId != null ? paymentMethodId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Paymentmethod)) {
            return false;
        }
        Paymentmethod other = (Paymentmethod) object;
        return !((this.paymentMethodId == null && other.paymentMethodId != null)
                || (this.paymentMethodId != null && !this.paymentMethodId.equals(other.paymentMethodId)));
    }

    @Override
    public String toString() {
        return "dto.Paymentmethod[ paymentMethodId=" + paymentMethodId + " ]";
    }
}
