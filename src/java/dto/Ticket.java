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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Ticket")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Ticket.findAll", query = "SELECT t FROM Ticket t"),
    @NamedQuery(name = "Ticket.findByTicketId", query = "SELECT t FROM Ticket t WHERE t.ticketId = :ticketId"),
    @NamedQuery(name = "Ticket.findByBookingId", query = "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId"),
    @NamedQuery(name = "Ticket.findByEntryTime", query = "SELECT t FROM Ticket t WHERE t.entryTime = :entryTime"),
    @NamedQuery(name = "Ticket.findByEntryImageUrl", query = "SELECT t FROM Ticket t WHERE t.entryImageUrl = :entryImageUrl"),
    @NamedQuery(name = "Ticket.findByLicensePlateSnapshot", query = "SELECT t FROM Ticket t WHERE t.licensePlateSnapshot = :licensePlateSnapshot"),
    @NamedQuery(name = "Ticket.findByQrCode", query = "SELECT t FROM Ticket t WHERE t.qrCode = :qrCode"),
    @NamedQuery(name = "Ticket.findByQrToken", query = "SELECT t FROM Ticket t WHERE t.qrToken = :qrToken"),
    @NamedQuery(name = "Ticket.findByStatus", query = "SELECT t FROM Ticket t WHERE t.status = :status"),
    @NamedQuery(name = "Ticket.findByCheckOutTime", query = "SELECT t FROM Ticket t WHERE t.checkOutTime = :checkOutTime"),
    @NamedQuery(name = "Ticket.findByNote", query = "SELECT t FROM Ticket t WHERE t.note = :note")})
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
    @Column(name = "qr_token")
    private String qrToken;
    @Column(name = "ticket_code")
    private String ticketCode;
    @Column(name = "qr_token_expires_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date qrTokenExpiresAt;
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

    public Ticket(Integer ticketId) {
        this.ticketId = ticketId;
    }

    public Ticket(Integer ticketId, String status) {
        this.ticketId = ticketId;
        this.status = status;
    }

    public Integer getTicketId() {
        return ticketId;
    }

    public void setTicketId(Integer ticketId) {
        this.ticketId = ticketId;
    }

    public Integer getBookingId() {
        return bookingId;
    }

    public void setBookingId(Integer bookingId) {
        this.bookingId = bookingId;
    }

    public Date getEntryTime() {
        return entryTime;
    }

    public void setEntryTime(Date entryTime) {
        this.entryTime = entryTime;
    }

    public String getEntryImageUrl() {
        return entryImageUrl;
    }

    public void setEntryImageUrl(String entryImageUrl) {
        this.entryImageUrl = entryImageUrl;
    }

    public String getLicensePlateSnapshot() {
        return licensePlateSnapshot;
    }

    public void setLicensePlateSnapshot(String licensePlateSnapshot) {
        this.licensePlateSnapshot = licensePlateSnapshot;
    }

    public String getQrCode() {
        return qrCode;
    }

    public void setQrCode(String qrCode) {
        this.qrCode = qrCode;
    }

    public String getQrToken() {
        return qrToken;
    }

    public void setQrToken(String qrToken) {
        this.qrToken = qrToken;
    }

    public String getTicketCode() {
        return ticketCode;
    }

    public void setTicketCode(String ticketCode) {
        this.ticketCode = ticketCode;
    }

    public Date getQrTokenExpiresAt() {
        return qrTokenExpiresAt;
    }

    public void setQrTokenExpiresAt(Date qrTokenExpiresAt) {
        this.qrTokenExpiresAt = qrTokenExpiresAt;
    }

    public String getGuestClaimToken() {
        return guestClaimToken;
    }

    public void setGuestClaimToken(String guestClaimToken) {
        this.guestClaimToken = guestClaimToken;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Date getCheckOutTime() {
        return checkOutTime;
    }

    public void setCheckOutTime(Date checkOutTime) {
        this.checkOutTime = checkOutTime;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Date getExpectedCheckOutAt() {
        return expectedCheckOutAt;
    }

    public void setExpectedCheckOutAt(Date expectedCheckOutAt) {
        this.expectedCheckOutAt = expectedCheckOutAt;
    }

    public Staff getCheckInBy() {
        return checkInBy;
    }

    public void setCheckInBy(Staff checkInBy) {
        this.checkInBy = checkInBy;
    }

    public Staff getCheckOutBy() {
        return checkOutBy;
    }

    public void setCheckOutBy(Staff checkOutBy) {
        this.checkOutBy = checkOutBy;
    }

    public Vehicle getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Vehicle vehicleId) {
        this.vehicleId = vehicleId;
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

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }

    public MonthlyPass getMonthlyPass() {
        return monthlyPass;
    }

    public void setMonthlyPass(MonthlyPass monthlyPass) {
        this.monthlyPass = monthlyPass;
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
