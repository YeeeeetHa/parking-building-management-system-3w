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
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Term purchase / renewal snapshot for a {@link MonthlyPass}.
 * Maps to the {@code monthly_pass_renewal} table.
 */
@Entity
@Table(name = "monthly_pass_renewal")
@Getter
@Setter
@NoArgsConstructor
public class MonthlyPassRenewal implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "renewal_id")
    private Integer renewalId;

    @JoinColumn(name = "pass_id", referencedColumnName = "pass_id")
    @ManyToOne(optional = false)
    private MonthlyPass pass;

    @Column(name = "previous_end_date")
    @Temporal(TemporalType.DATE)
    private Date previousEndDate;

    @Basic(optional = false)
    @Column(name = "new_end_date")
    @Temporal(TemporalType.DATE)
    private Date newEndDate;

    @Basic(optional = false)
    @Column(name = "price_snapshot")
    private BigDecimal priceSnapshot;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Override
    public int hashCode() {
        return renewalId != null ? renewalId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof MonthlyPassRenewal)) {
            return false;
        }
        MonthlyPassRenewal other = (MonthlyPassRenewal) object;
        return !((this.renewalId == null && other.renewalId != null)
                || (this.renewalId != null && !this.renewalId.equals(other.renewalId)));
    }

    @Override
    public String toString() {
        return "dto.MonthlyPassRenewal[ renewalId=" + renewalId + " ]";
    }
}
