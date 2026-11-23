package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Represents a monthly pass pricing plan within the parking system.
 * Maps to the {@code monthly_pass_plan} table.
 */
@Entity
@Table(name = "monthly_pass_plan")
@Getter
@Setter
@NoArgsConstructor
public class MonthlyPassPlan implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "plan_id")
    private Integer planId;

    @Basic(optional = false)
    @Column(name = "plan_name")
    private String planName;

    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleType;

    @JoinColumn(name = "area_id", referencedColumnName = "area_id")
    @ManyToOne
    private Parkingarea area;

    @Basic(optional = false)
    @Column(name = "monthly_price")
    private BigDecimal monthlyPrice;

    @Column(name = "description")
    private String description;

    @Basic(optional = false)
    @Column(name = "is_active")
    private Boolean isActive = Boolean.TRUE;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "plan")
    private List<MonthlyPass> monthlyPassList;

    public MonthlyPassPlan(Integer planId) {
        this.planId = planId;
    }

    @Override
    public int hashCode() {
        return planId != null ? planId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof MonthlyPassPlan)) {
            return false;
        }
        MonthlyPassPlan other = (MonthlyPassPlan) object;
        return !((this.planId == null && other.planId != null)
                || (this.planId != null && !this.planId.equals(other.planId)));
    }

    @Override
    public String toString() {
        return "dto.MonthlyPassPlan[ planId=" + planId + " ]";
    }
}
