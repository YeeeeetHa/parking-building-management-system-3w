/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Staff entity mapping for the database table storing system users, managers, and attendants.
 */
@Entity
@Table(name = "Staff")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Staff.findAll", query = "SELECT s FROM Staff s"),
    @NamedQuery(name = "Staff.findByStaffId", query = "SELECT s FROM Staff s WHERE s.staffId = :staffId"),
    @NamedQuery(name = "Staff.findByName", query = "SELECT s FROM Staff s WHERE s.name = :name"),
    @NamedQuery(name = "Staff.findByPhone", query = "SELECT s FROM Staff s WHERE s.phone = :phone"),
    @NamedQuery(name = "Staff.findByEmail", query = "SELECT s FROM Staff s WHERE s.email = :email"),
    @NamedQuery(name = "Staff.findByRole", query = "SELECT s FROM Staff s WHERE s.role = :role"),
    @NamedQuery(name = "Staff.findByCreateAt", query = "SELECT s FROM Staff s WHERE s.createAt = :createAt"),
    @NamedQuery(name = "Staff.findByStatus", query = "SELECT s FROM Staff s WHERE s.status = :status"),
    @NamedQuery(name = "Staff.findByPassword", query = "SELECT s FROM Staff s WHERE s.password = :password"),
    @NamedQuery(name = "Staff.findByProfilePicture", query = "SELECT s FROM Staff s WHERE s.profilePicture = :profilePicture"),
    @NamedQuery(name = "Staff.findByDescription", query = "SELECT s FROM Staff s WHERE s.description = :description")})
public class Staff implements Serializable {

    private static final long serialVersionUID = 1L;
    
    /* ── Primary Key ───────────────────────────────────────── */
    // Configures auto-increment identity strategy matching MS SQL Server staff_id identity column
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "staff_id")
    private Integer staffId;
    @Basic(optional = false)
    @Column(name = "name")
    private String name;
    @Column(name = "phone")
    private String phone;
    @Basic(optional = false)
    @Column(name = "email")
    private String email;
    @Basic(optional = false)
    @Column(name = "role")
    private String role;
    @Basic(optional = false)
    @Column(name = "create_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createAt;
    @Basic(optional = false)
    @Column(name = "status")
    private String status;
    @Basic(optional = false)
    @Column(name = "password")
    private String password;
    @Column(name = "profile_picture")
    private String profilePicture;
    @Column(name = "description")
    private String description;
    @Basic(optional = false)
    @Column(name = "failed_attempts")
    private Integer failedAttempts = 0;
    @Column(name = "locked_until")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lockedUntil;
    @OneToMany(mappedBy = "checkInBy")
    private List<Ticket> ticketList;
    @OneToMany(mappedBy = "checkOutBy")
    private List<Ticket> ticketList1;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "staffId")
    private List<Parkinglog> parkinglogList;
    @OneToMany(mappedBy = "createdBy")
    private List<Refundexception> refundexceptionList;
    @OneToMany(mappedBy = "handledBy")
    private List<Refundexception> refundexceptionList1;
    @OneToMany(mappedBy = "staffId")
    private List<Auditlog> auditlogList;

    public Staff() {
    }

    public Staff(Integer staffId) {
        this.staffId = staffId;
    }

    public Staff(Integer staffId, String name, String email, String role, Date createAt, String status, String password) {
        this.staffId = staffId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.createAt = createAt;
        this.status = status;
        this.password = password;
    }

    public Integer getStaffId() {
        return staffId;
    }

    public void setStaffId(Integer staffId) {
        this.staffId = staffId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Date getCreateAt() {
        return createAt;
    }

    public void setCreateAt(Date createAt) {
        this.createAt = createAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getProfilePicture() {
        return profilePicture;
    }

    public void setProfilePicture(String profilePicture) {
        this.profilePicture = profilePicture;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getFailedAttempts() {
        return failedAttempts;
    }

    public void setFailedAttempts(Integer failedAttempts) {
        this.failedAttempts = failedAttempts;
    }

    public Date getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Date lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    @XmlTransient
    public List<Ticket> getTicketList() {
        return ticketList;
    }

    public void setTicketList(List<Ticket> ticketList) {
        this.ticketList = ticketList;
    }

    @XmlTransient
    public List<Ticket> getTicketList1() {
        return ticketList1;
    }

    public void setTicketList1(List<Ticket> ticketList1) {
        this.ticketList1 = ticketList1;
    }

    @XmlTransient
    public List<Parkinglog> getParkinglogList() {
        return parkinglogList;
    }

    public void setParkinglogList(List<Parkinglog> parkinglogList) {
        this.parkinglogList = parkinglogList;
    }

    @XmlTransient
    public List<Refundexception> getRefundexceptionList() {
        return refundexceptionList;
    }

    public void setRefundexceptionList(List<Refundexception> refundexceptionList) {
        this.refundexceptionList = refundexceptionList;
    }

    @XmlTransient
    public List<Refundexception> getRefundexceptionList1() {
        return refundexceptionList1;
    }

    public void setRefundexceptionList1(List<Refundexception> refundexceptionList1) {
        this.refundexceptionList1 = refundexceptionList1;
    }

    @XmlTransient
    public List<Auditlog> getAuditlogList() {
        return auditlogList;
    }

    public void setAuditlogList(List<Auditlog> auditlogList) {
        this.auditlogList = auditlogList;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (staffId != null ? staffId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Staff)) {
            return false;
        }
        Staff other = (Staff) object;
        if ((this.staffId == null && other.staffId != null) || (this.staffId != null && !this.staffId.equals(other.staffId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Staff[ staffId=" + staffId + " ]";
    }
    
}
