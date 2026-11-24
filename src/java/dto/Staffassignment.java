package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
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
 * Shift assignment of a staff/attendant.
 * Maps to {@code staff_assignment}.
 */
@Entity
@Table(name = "staff_assignment")
@Getter
@Setter
@NoArgsConstructor
public class Staffassignment implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "assignment_id")
    private Integer assignmentId;

    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff staffId;

    @JoinColumn(name = "assigned_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff assignedByStaffId;

    @JoinColumn(name = "shift_template_id", referencedColumnName = "shift_template_id")
    @ManyToOne(optional = true)
    private Shifttemplate shiftTemplateId;

    @Basic(optional = false)
    @Column(name = "duty_type")
    private String dutyType = "BOTH";

    @Basic(optional = false)
    @Column(name = "start_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date startAt;

    @Basic(optional = false)
    @Column(name = "end_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date endAt;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "SCHEDULED";

    @Column(name = "note")
    private String note;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    @Override
    public int hashCode() {
        return assignmentId != null ? assignmentId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Staffassignment)) {
            return false;
        }
        Staffassignment other = (Staffassignment) object;
        return !((this.assignmentId == null && other.assignmentId != null)
                || (this.assignmentId != null && !this.assignmentId.equals(other.assignmentId)));
    }

    @Override
    public String toString() {
        return "dto.Staffassignment[ assignmentId=" + assignmentId + " ]";
    }
}
