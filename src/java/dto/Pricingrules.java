package dto;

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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents pricing configurations applied to parking services.
 * Specifies rates based on vehicle types, days, and time frames.
 * Maps to the "Pricing_rules" database table.
 */
@Entity
@Table(name = "Pricing_rules")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Pricingrules.findAll", query = "SELECT p FROM Pricingrules p"),
    @NamedQuery(name = "Pricingrules.findByRuleId", query = "SELECT p FROM Pricingrules p WHERE p.ruleId = :ruleId"),
    @NamedQuery(name = "Pricingrules.findByStartTime", query = "SELECT p FROM Pricingrules p WHERE p.startTime = :startTime"),
    @NamedQuery(name = "Pricingrules.findByEndTime", query = "SELECT p FROM Pricingrules p WHERE p.endTime = :endTime"),
    @NamedQuery(name = "Pricingrules.findByDayType", query = "SELECT p FROM Pricingrules p WHERE p.dayType = :dayType"),
    @NamedQuery(name = "Pricingrules.findByFirstHourPrice", query = "SELECT p FROM Pricingrules p WHERE p.firstHourPrice = :firstHourPrice"),
    @NamedQuery(name = "Pricingrules.findByNextHourPrice", query = "SELECT p FROM Pricingrules p WHERE p.nextHourPrice = :nextHourPrice"),
    @NamedQuery(name = "Pricingrules.findByMaxDailyPrice", query = "SELECT p FROM Pricingrules p WHERE p.maxDailyPrice = :maxDailyPrice"),
    @NamedQuery(name = "Pricingrules.findByIsActive", query = "SELECT p FROM Pricingrules p WHERE p.isActive = :isActive"),
    @NamedQuery(name = "Pricingrules.findByEffectiveFrom", query = "SELECT p FROM Pricingrules p WHERE p.effectiveFrom = :effectiveFrom"),
    @NamedQuery(name = "Pricingrules.findByEffectiveTo", query = "SELECT p FROM Pricingrules p WHERE p.effectiveTo = :effectiveTo")})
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
     * Time of day when the pricing rule starts applying.
     * Maps to the "start_time" column.
     */
    @Basic(optional = false)
    @Column(name = "start_time")
    @Temporal(TemporalType.TIME)
    private Date startTime;

    /**
     * Time of day when the pricing rule stops applying.
     * Maps to the "end_time" column.
     */
    @Basic(optional = false)
    @Column(name = "end_time")
    @Temporal(TemporalType.TIME)
    private Date endTime;

    /**
     * Categorization of the day (e.g., Weekday, Weekend, Holiday).
     * Maps to the "day_type" column.
     */
    @Basic(optional = false)
    @Column(name = "day_type")
    private String dayType;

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
     * Default constructor for creating an empty Pricingrules instance.
     */
    public Pricingrules() {
    }

    /**
     * Constructor for creating a Pricingrules instance with a specific ID.
     *
     * @param ruleId Unique identifier of the pricing rule.
     */
    public Pricingrules(Integer ruleId) {
        this.ruleId = ruleId;
    }

    /**
     * Constructor for initializing mandatory fields of the Pricingrules.
     *
     * @param ruleId Unique identifier of the rule.
     * @param startTime Starting time of the rule application.
     * @param endTime Ending time of the rule application.
     * @param dayType Type of day for the rule.
     * @param firstHourPrice Price for the first hour.
     * @param nextHourPrice Price for subsequent hours.
     * @param maxDailyPrice Maximum daily cap.
     * @param isActive Activation status.
     * @param effectiveFrom Start date of validity.
     * @param effectiveTo End date of validity.
     */
    public Pricingrules(Integer ruleId, Date startTime, Date endTime, String dayType, BigDecimal firstHourPrice, BigDecimal nextHourPrice, BigDecimal maxDailyPrice, boolean isActive, Date effectiveFrom, Date effectiveTo) {
        this.ruleId = ruleId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.dayType = dayType;
        this.firstHourPrice = firstHourPrice;
        this.nextHourPrice = nextHourPrice;
        this.maxDailyPrice = maxDailyPrice;
        this.isActive = isActive;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the pricing rule identifier.
     *
     * @return The rule ID.
     */
    public Integer getRuleId() {
        return ruleId;
    }

    /**
     * Sets the pricing rule identifier.
     *
     * @param ruleId The new rule ID.
     */
    public void setRuleId(Integer ruleId) {
        this.ruleId = ruleId;
    }

    /**
     * Retrieves the start time for the pricing rule.
     *
     * @return The start time.
     */
    public Date getStartTime() {
        return startTime;
    }

    /**
     * Sets the start time for the pricing rule.
     *
     * @param startTime The new start time.
     */
    public void setStartTime(Date startTime) {
        this.startTime = startTime;
    }

    /**
     * Retrieves the end time for the pricing rule.
     *
     * @return The end time.
     */
    public Date getEndTime() {
        return endTime;
    }

    /**
     * Sets the end time for the pricing rule.
     *
     * @param endTime The new end time.
     */
    public void setEndTime(Date endTime) {
        this.endTime = endTime;
    }

    /**
     * Retrieves the day classification.
     *
     * @return The day type.
     */
    public String getDayType() {
        return dayType;
    }

    /**
     * Sets the day classification.
     *
     * @param dayType The new day type.
     */
    public void setDayType(String dayType) {
        this.dayType = dayType;
    }

    /**
     * Retrieves the cost of the first hour.
     *
     * @return The first hour price.
     */
    public BigDecimal getFirstHourPrice() {
        return firstHourPrice;
    }

    /**
     * Sets the cost of the first hour.
     *
     * @param firstHourPrice The new first hour price.
     */
    public void setFirstHourPrice(BigDecimal firstHourPrice) {
        this.firstHourPrice = firstHourPrice;
    }

    /**
     * Retrieves the cost of subsequent hours.
     *
     * @return The next hour price.
     */
    public BigDecimal getNextHourPrice() {
        return nextHourPrice;
    }

    /**
     * Sets the cost of subsequent hours.
     *
     * @param nextHourPrice The new next hour price.
     */
    public void setNextHourPrice(BigDecimal nextHourPrice) {
        this.nextHourPrice = nextHourPrice;
    }

    /**
     * Retrieves the maximum daily charge.
     *
     * @return The maximum daily price.
     */
    public BigDecimal getMaxDailyPrice() {
        return maxDailyPrice;
    }

    /**
     * Sets the maximum daily charge.
     *
     * @param maxDailyPrice The new maximum daily price.
     */
    public void setMaxDailyPrice(BigDecimal maxDailyPrice) {
        this.maxDailyPrice = maxDailyPrice;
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
     * Retrieves the date the rule becomes effective.
     *
     * @return The effective from date.
     */
    public Date getEffectiveFrom() {
        return effectiveFrom;
    }

    /**
     * Sets the date the rule becomes effective.
     *
     * @param effectiveFrom The new effective from date.
     */
    public void setEffectiveFrom(Date effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    /**
     * Retrieves the date the rule expires.
     *
     * @return The effective to date.
     */
    public Date getEffectiveTo() {
        return effectiveTo;
    }

    /**
     * Sets the date the rule expires.
     *
     * @param effectiveTo The new effective to date.
     */
    public void setEffectiveTo(Date effectiveTo) {
        this.effectiveTo = effectiveTo;
    }

    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    public Integer getReplacesRuleId() {
        return replacesRuleId;
    }

    public void setReplacesRuleId(Integer replacesRuleId) {
        this.replacesRuleId = replacesRuleId;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Retrieves the applicable vehicle type.
     *
     * @return The vehicle type entity.
     */
    public Vehicletype getVehicleTypeId() {
        return vehicleTypeId;
    }

    /**
     * Sets the applicable vehicle type.
     *
     * @param vehicleTypeId The new vehicle type entity.
     */
    public void setVehicleTypeId(Vehicletype vehicleTypeId) {
        this.vehicleTypeId = vehicleTypeId;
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
