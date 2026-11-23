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
 * Versioned pricing configuration for a vehicle type.
 * Maps to the {@code pricing_rule} table.
 */
@Entity
@Table(name = "pricing_rule")
@Getter
@Setter
@NoArgsConstructor
public class Pricingrules implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "rule_id")
    private Integer ruleId;

    @Basic(optional = false)
    @Column(name = "first_hour_price")
    private BigDecimal firstHourPrice;

    @Basic(optional = false)
    @Column(name = "next_hour_price")
    private BigDecimal nextHourPrice;

    @Basic(optional = false)
    @Column(name = "max_daily_price")
    private BigDecimal maxDailyPrice;

    @Basic(optional = false)
    @Column(name = "rounding_minutes")
    private Integer roundingMinutes = 60;

    @Basic(optional = false)
    @Column(name = "is_active")
    private boolean isActive = true;

    @Basic(optional = false)
    @Column(name = "effective_from")
    @Temporal(TemporalType.DATE)
    private Date effectiveFrom;

    @Basic(optional = false)
    @Column(name = "effective_to")
    @Temporal(TemporalType.DATE)
    private Date effectiveTo;

    @Basic(optional = false)
    @Column(name = "revision_no")
    private int revisionNo = 1;

    @Column(name = "replaces_rule_id")
    private Integer replacesRuleId;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleTypeId;

    public Pricingrules(Integer ruleId) {
        this.ruleId = ruleId;
    }

    public boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(boolean isActive) {
        this.isActive = isActive;
    }

    @Override
    public int hashCode() {
        return ruleId != null ? ruleId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Pricingrules)) {
            return false;
        }
        Pricingrules other = (Pricingrules) object;
        return !((this.ruleId == null && other.ruleId != null)
                || (this.ruleId != null && !this.ruleId.equals(other.ruleId)));
    }

    @Override
    public String toString() {
        return "dto.Pricingrules[ ruleId=" + ruleId + " ]";
    }
}
