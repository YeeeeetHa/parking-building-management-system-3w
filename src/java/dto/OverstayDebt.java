package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/** Tracks an overstay fee that was not settled at checkout. */
@Entity
@Table(name = "Overstay_debt")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "OverstayDebt.findAll",
            query = "SELECT d FROM OverstayDebt d ORDER BY d.createdAt DESC"),
    @NamedQuery(name = "OverstayDebt.findPending",
            query = "SELECT d FROM OverstayDebt d WHERE d.status = 'PENDING' ORDER BY d.dueAt, d.overstayDebtId"),
    @NamedQuery(name = "OverstayDebt.findExpired",
            query = "SELECT d FROM OverstayDebt d WHERE d.status = 'PENDING' AND d.dueAt < :asOf ORDER BY d.dueAt, d.overstayDebtId"),
    @NamedQuery(name = "OverstayDebt.findByTxnRef",
            query = "SELECT d FROM OverstayDebt d WHERE d.vnpayTxnRef = :txnRef"),
    @NamedQuery(name = "OverstayDebt.findByCustomer",
            query = "SELECT d FROM OverstayDebt d WHERE d.customerId = :customerId ORDER BY d.createdAt DESC"),
    @NamedQuery(name = "OverstayDebt.findOutstandingByCustomer",
            query = "SELECT d FROM OverstayDebt d WHERE d.customerId = :customerId AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED') ORDER BY d.dueAt, d.overstayDebtId")
})
public class OverstayDebt implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "overstay_debt_id")
    private Integer overstayDebtId;

    @Basic(optional = false)
    @Column(name = "booking_id")
    private Integer bookingId;

    @Column(name = "ticket_id")
    private Integer ticketId;

    @Column(name = "customer_id")
    private Integer customerId;

    @Basic(optional = false)
    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "customer_email")
    private String customerEmail;

    @Basic(optional = false)
    @Column(name = "license_plate")
    private String licensePlate;

    @Basic(optional = false)
    @Column(name = "amount")
    private BigDecimal amount;

    @Basic(optional = false)
    @Column(name = "due_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dueAt;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "PENDING";

    @Column(name = "vnpay_txn_ref")
    private String vnpayTxnRef;

    @Column(name = "blacklist_id")
    private Integer blacklistId;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "paid_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date paidAt;

    public OverstayDebt() {
    }

    public OverstayDebt(Integer overstayDebtId) {
        this.overstayDebtId = overstayDebtId;
    }

    public Integer getOverstayDebtId() { return overstayDebtId; }
    public void setOverstayDebtId(Integer overstayDebtId) { this.overstayDebtId = overstayDebtId; }
    public Integer getBookingId() { return bookingId; }
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }
    public Integer getTicketId() { return ticketId; }
    public void setTicketId(Integer ticketId) { this.ticketId = ticketId; }
    public Integer getCustomerId() { return customerId; }
    public void setCustomerId(Integer customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public String getLicensePlate() { return licensePlate; }
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public Date getDueAt() { return dueAt; }
    public void setDueAt(Date dueAt) { this.dueAt = dueAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVnpayTxnRef() { return vnpayTxnRef; }
    public void setVnpayTxnRef(String vnpayTxnRef) { this.vnpayTxnRef = vnpayTxnRef; }
    public Integer getBlacklistId() { return blacklistId; }
    public void setBlacklistId(Integer blacklistId) { this.blacklistId = blacklistId; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public Date getPaidAt() { return paidAt; }
    public void setPaidAt(Date paidAt) { this.paidAt = paidAt; }

    @Override
    public int hashCode() {
        return overstayDebtId == null ? 0 : overstayDebtId.hashCode();
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof OverstayDebt)) return false;
        OverstayDebt other = (OverstayDebt) object;
        return (overstayDebtId != null || other.overstayDebtId == null)
                && (overstayDebtId == null || overstayDebtId.equals(other.overstayDebtId));
    }

    @Override
    public String toString() {
        return "dto.OverstayDebt[ overstayDebtId=" + overstayDebtId + " ]";
    }
}
