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
 * Represents pricing configurations applied to parking services.
 * Specifies rates based on vehicle types, days, and time frames.
 * Maps to the "Pricing_rules" database table.
 */
@Entity
@Table(name = "Pricing_rules")
@Getter
@Setter
@NoArgsConstructor
public class Pricingrules implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the pricing rule.
     * Maps to the "rule_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "rule_id")
    private Integer ruleId;

    /**
     * Cost charged for the first hour of parking.
     * Maps to the "first_hour_price" column.
     */
    @Basic(optional = false)
    @Column(name = "first_hour_price")
    private BigDecimal firstHourPrice;

    /**
     * Cost charged for each subsequent hour of parking.
     * Maps to the "next_hour_price" column.
     */
    @Basic(optional = false)
    @Column(name = "next_hour_price")
    private BigDecimal nextHourPrice;

    /**
     * Maximum cost that can be accumulated in a single day.
     * Maps to the "max_daily_price" column.
     */
    @Basic(optional = false)
    @Column(name = "max_daily_price")
    private BigDecimal maxDailyPrice;

    /**
     * Flag indicating if the pricing rule is currently enforced.
     * Maps to the "is_active" column.
     */
    @Basic(optional = false)
    @Column(name = "is_active")
    private boolean isActive;

    /**
     * Date from which the pricing rule becomes valid.
     * Maps to the "effective_from" column.
     */
    @Basic(optional = false)
    @Column(name = "effective_from")
    @Temporal(TemporalType.DATE)
    private Date effectiveFrom;

    /**
     * Date until which the pricing rule remains valid.
     * Maps to the "effective_to" column.
     */
    @Basic(optional = false)
    @Column(name = "effective_to")
    @Temporal(TemporalType.DATE)
    private Date effectiveTo;

    /** Monotonic revision within a logical tariff history. */
    @Basic(optional = false)
    @Column(name = "revision_no")
    private int revisionNo = 1;

    /** Previous immutable tariff row, if this row was created as a revision. */
    @Column(name = "replaces_rule_id")
    private Integer replacesRuleId;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Vehicle type to which this pricing rule applies.
     * Maps to the "vehicle_type_id" foreign key column.
     */
    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleTypeId;

    /* ── Constructors ───────────────────────────────── */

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

    /* ── Overrides ──────────────────────────────────── */

    /**
     * Calculates the hash code based on the rule ID.
     *
     * @return The computed hash code.
     */
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (ruleId != null ? ruleId.hashCode() : 0);
        return hash;
    }

    /**
     * Compares this instance with another object for equality based on the rule ID.
     *
     * @param object The object to compare against.
     * @return True if both objects represent the same database row, false otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Pricingrules)) {
            return false;
        }
        Pricingrules other = (Pricingrules) object;
        if ((this.ruleId == null && other.ruleId != null) || (this.ruleId != null && !this.ruleId.equals(other.ruleId))) {
            return false;
        }
        return true;
    }

    /**
     * Returns a string representation of the pricing rule entry.
     *
     * @return A formatted string containing the rule ID.
     */
    @Override
    public String toString() {
        return "dto.Pricingrules[ ruleId=" + ruleId + " ]";
    }
}
