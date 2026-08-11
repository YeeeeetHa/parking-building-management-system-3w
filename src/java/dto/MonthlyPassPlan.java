/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a monthly pass pricing plan within the parking system.
 * Maps to the "Monthly_pass_plan" database table.
 */
@Entity
@Table(name = "Monthly_pass_plan")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "MonthlyPassPlan.findAll", query = "SELECT m FROM MonthlyPassPlan m"),
    @NamedQuery(name = "MonthlyPassPlan.findByPlanId", query = "SELECT m FROM MonthlyPassPlan m WHERE m.planId = :planId"),
    @NamedQuery(name = "MonthlyPassPlan.findByIsActive", query = "SELECT m FROM MonthlyPassPlan m WHERE m.isActive = :isActive")})
public class MonthlyPassPlan implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Unique identifier for the monthly pass plan.
     * Maps to the "plan_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "plan_id")
    private Integer planId;

    /**
     * Display name of the plan (e.g., "Monthly Motorbike Pass").
     * Maps to the "plan_name" column.
     */
    @Basic(optional = false)
    @Column(name = "plan_name")
    private String planName;

    /**
     * Applicable vehicle type for this subscription plan.
     * Maps via foreign key to the "vehicle_type_id" column.
     */
    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleType;

    /**
     * Optional designated parking area for this plan.
     * Maps via foreign key to the "area_id" column.
     */
    @JoinColumn(name = "area_id", referencedColumnName = "area_id")
    @ManyToOne
    private Parkingarea area;

    /**
     * Monthly subscription price in VND.
     * Maps to the "monthly_price" column.
     */
    @Basic(optional = false)
    @Column(name = "monthly_price")
    private BigDecimal monthlyPrice;

    /**
     * Description of benefits and rules of the plan.
     * Maps to the "description" column.
     */
    @Column(name = "description")
    private String description;

    /**
     * Whether the plan is currently active and available for subscription.
     * Maps to the "is_active" column.
     */
    @Basic(optional = false)
    @Column(name = "is_active")
    private Boolean isActive = true;

    /**
     * Timestamp recording when the plan was created.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Collection of active and historical monthly passes under this plan.
     */
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "plan")
    private List<MonthlyPass> monthlyPassList;

    public MonthlyPassPlan() {
    }

    public MonthlyPassPlan(Integer planId) {
        this.planId = planId;
    }

    public Integer getPlanId() {
        return planId;
    }

    public void setPlanId(Integer planId) {
        this.planId = planId;
    }

    public String getPlanName() {
        return planName;
    }

    public void setPlanName(String planName) {
        this.planName = planName;
    }

    public Vehicletype getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(Vehicletype vehicleType) {
        this.vehicleType = vehicleType;
    }

    public Parkingarea getArea() {
        return area;
    }

    public void setArea(Parkingarea area) {
        this.area = area;
    }

    public BigDecimal getMonthlyPrice() {
        return monthlyPrice;
    }

    public void setMonthlyPrice(BigDecimal monthlyPrice) {
        this.monthlyPrice = monthlyPrice;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    @XmlTransient
    public List<MonthlyPass> getMonthlyPassList() {
        return monthlyPassList;
    }

    public void setMonthlyPassList(List<MonthlyPass> monthlyPassList) {
        this.monthlyPassList = monthlyPassList;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (planId != null ? planId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof MonthlyPassPlan)) {
            return false;
        }
        MonthlyPassPlan other = (MonthlyPassPlan) object;
        return !((this.planId == null && other.planId != null) || (this.planId != null && !this.planId.equals(other.planId)));
    }

    @Override
    public String toString() {
        return "dto.MonthlyPassPlan[ planId=" + planId + " ]";
    }
}
