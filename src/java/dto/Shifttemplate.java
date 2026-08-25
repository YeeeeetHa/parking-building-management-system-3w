package dto;

import java.io.Serializable;
import java.util.Date;
import javax.persistence.Access;
import javax.persistence.AccessType;
import javax.persistence.Basic;
import javax.persistence.Cacheable;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Reusable shift hours catalog. Maps to {@code dbo.Shift_template}.
 */
@Entity
@Cacheable(false)
@Access(AccessType.FIELD)
@Table(name = "Shift_template")
@XmlRootElement
public class Shifttemplate implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "shift_template_id")
    private Integer shiftTemplateId;

    @Basic(optional = false)
    @Column(name = "name")
    private String name;

    @Basic(optional = false)
    @Column(name = "start_time")
    @Temporal(TemporalType.TIME)
    private Date startTime;

    @Basic(optional = false)
    @Column(name = "end_time")
    @Temporal(TemporalType.TIME)
    private Date endTime;

    @Basic(optional = false)
    @Column(name = "crosses_midnight")
    private Boolean crossesMidnight = Boolean.FALSE;

    @Basic(optional = false)
    @Column(name = "sort_order")
    private Integer sortOrder = Integer.valueOf(0);

    @Basic(optional = false)
    @Column(name = "is_active")
    private Boolean isActive = Boolean.TRUE;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    public Shifttemplate() {
    }

    public Integer getShiftTemplateId() {
        return shiftTemplateId;
    }

    public void setShiftTemplateId(Integer shiftTemplateId) {
        this.shiftTemplateId = shiftTemplateId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Date getStartTime() {
        return startTime;
    }

    public void setStartTime(Date startTime) {
        this.startTime = startTime;
    }

    public Date getEndTime() {
        return endTime;
    }

    public void setEndTime(Date endTime) {
        this.endTime = endTime;
    }

    public Boolean getCrossesMidnight() {
        return crossesMidnight;
    }

    public void setCrossesMidnight(Boolean crossesMidnight) {
        this.crossesMidnight = crossesMidnight;
    }

    public boolean crossesMidnight() {
        return Boolean.TRUE.equals(crossesMidnight);
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(isActive);
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public int hashCode() {
        return shiftTemplateId == null ? 0 : shiftTemplateId.hashCode();
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Shifttemplate)) {
            return false;
        }
        Shifttemplate other = (Shifttemplate) object;
        if (this.shiftTemplateId == null || other.shiftTemplateId == null) {
            return false;
        }
        return this.shiftTemplateId.equals(other.shiftTemplateId);
    }

    @Override
    public String toString() {
        return "dto.Shifttemplate[ shiftTemplateId=" + shiftTemplateId + " ]";
    }
}
