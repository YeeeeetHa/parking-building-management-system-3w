/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Staff entity mapping for the database table storing system users, managers, and attendants.
 */
@Entity
@Table(name = "Staff")
@Getter
@Setter
@NoArgsConstructor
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

    public Staff(Integer staffId) {
        this.staffId = staffId;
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
