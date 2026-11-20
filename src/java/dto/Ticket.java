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
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Ticket")
public class Ticket implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Column(name = "ticket_id")
    private Integer ticketId;
    @Column(name = "booking_id")
    private Integer bookingId;
    @Column(name = "entry_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date entryTime;
    @Column(name = "entry_image_url")
    private String entryImageUrl;
    @Column(name = "license_plate_snapshot")
    private String licensePlateSnapshot;
    @Column(name = "qr_code")
    private String qrCode;
    @Column(name = "ticket_code")
    private String ticketCode;
    @Column(name = "guest_claim_token")
    private String guestClaimToken;
    @Basic(optional = false)
    @Column(name = "status")
    private String status;
    @Column(name = "check_out_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date checkOutTime;
    @Column(name = "note")
    private String note;
    @Column(name = "expected_check_out_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date expectedCheckOutAt;
    @JoinColumn(name = "check_in_by", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff checkInBy;
    @JoinColumn(name = "check_out_by", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff checkOutBy;
    @JoinColumn(name = "vehicle_id", referencedColumnName = "vehicle_id")
    @ManyToOne
    private Vehicle vehicleId;
    @JoinColumn(name = "monthly_pass_id", referencedColumnName = "pass_id")
    @ManyToOne
    private MonthlyPass monthlyPass;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "ticketId")
    private List<Parkinglog> parkinglogList;
    @OneToMany(mappedBy = "ticketId")
    private List<Refundexception> refundexceptionList;
    @OneToOne(cascade = CascadeType.ALL, mappedBy = "ticketId")
    private Payment payment;

    public Ticket() {
    }

    public Integer getTicketId() {
        return ticketId;
    }

    public Date getEntryTime() {
        return entryTime;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Date getExpectedCheckOutAt() {
        return expectedCheckOutAt;
    }

    public Payment getPayment() {
        return payment;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (ticketId != null ? ticketId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Ticket)) {
            return false;
        }
        Ticket other = (Ticket) object;
        if ((this.ticketId == null && other.ticketId != null) || (this.ticketId != null && !this.ticketId.equals(other.ticketId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Ticket[ ticketId=" + ticketId + " ]";
    }
    
}
