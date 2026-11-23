package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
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

/**
 * Reusable shift hours catalog. Maps to {@code shift_template}.
 */
@Entity
@Cacheable(false)
@Access(AccessType.FIELD)
@Table(name = "shift_template")
@Getter
@Setter
@NoArgsConstructor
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

    @Column(name = "crosses_midnight", insertable = false, updatable = false)
    private Boolean crossesMidnight;

    @Basic(optional = false)
    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    @Basic(optional = false)
    @Column(name = "is_active")
    private Boolean isActive = Boolean.TRUE;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    public boolean crossesMidnight() {
        if (crossesMidnight != null) {
            return crossesMidnight.booleanValue();
        }
        return startTime != null && endTime != null && !endTime.after(startTime);
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(isActive);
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
