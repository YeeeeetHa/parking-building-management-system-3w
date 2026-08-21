package dto;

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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Shift assignment of a staff/attendant to a building for a time window.
 * Maps to {@code dbo.Staff_assignment}.
 */
@Entity
@Table(name = "Staff_assignment")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Staffassignment.findAll", query = "SELECT s FROM Staffassignment s"),
    @NamedQuery(name = "Staffassignment.findByAssignmentId",
            query = "SELECT s FROM Staffassignment s WHERE s.assignmentId = :assignmentId"),
    @NamedQuery(name = "Staffassignment.findByStatus",
            query = "SELECT s FROM Staffassignment s WHERE s.status = :status")
})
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

    @JoinColumn(name = "building_id", referencedColumnName = "building_id")
    @ManyToOne(optional = false)
    private Building buildingId;

    @JoinColumn(name = "floor_id", referencedColumnName = "floor_id")
    @ManyToOne(optional = true)
    private Floor floorId;

    @JoinColumn(name = "area_id", referencedColumnName = "area_id")
    @ManyToOne(optional = true)
    private Parkingarea areaId;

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
    private Date createdAt;

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    public Staffassignment() {
    }

    public Staffassignment(Integer assignmentId) {
        this.assignmentId = assignmentId;
    }

    public Integer getAssignmentId() {
        return assignmentId;
    }

    public void setAssignmentId(Integer assignmentId) {
        this.assignmentId = assignmentId;
    }

    public Staff getStaffId() {
        return staffId;
    }

    public void setStaffId(Staff staffId) {
        this.staffId = staffId;
    }

    public Staff getAssignedByStaffId() {
        return assignedByStaffId;
    }

    public void setAssignedByStaffId(Staff assignedByStaffId) {
        this.assignedByStaffId = assignedByStaffId;
    }

    public Building getBuildingId() {
        return buildingId;
    }

    public void setBuildingId(Building buildingId) {
        this.buildingId = buildingId;
    }

    public Floor getFloorId() {
        return floorId;
    }

    public void setFloorId(Floor floorId) {
        this.floorId = floorId;
    }

    public Parkingarea getAreaId() {
        return areaId;
    }

    public void setAreaId(Parkingarea areaId) {
        this.areaId = areaId;
    }

    public Shifttemplate getShiftTemplateId() {
        return shiftTemplateId;
    }

    public void setShiftTemplateId(Shifttemplate shiftTemplateId) {
        this.shiftTemplateId = shiftTemplateId;
    }

    public String getDutyType() {
        return dutyType;
    }

    public void setDutyType(String dutyType) {
        this.dutyType = dutyType;
    }

    public Date getStartAt() {
        return startAt;
    }

    public void setStartAt(Date startAt) {
        this.startAt = startAt;
    }

    public Date getEndAt() {
        return endAt;
    }

    public void setEndAt(Date endAt) {
        this.endAt = endAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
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
        int hash = 0;
        hash += (assignmentId != null ? assignmentId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Staffassignment)) {
            return false;
        }
        Staffassignment other = (Staffassignment) object;
        if ((this.assignmentId == null && other.assignmentId != null)
                || (this.assignmentId != null && !this.assignmentId.equals(other.assignmentId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Staffassignment[ assignmentId=" + assignmentId + " ]";
    }
}
