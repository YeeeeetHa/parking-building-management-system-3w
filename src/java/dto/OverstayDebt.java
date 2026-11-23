package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;

/**
 * Tracks an overstay fee that was not settled at checkout.
 * Maps to the {@code overstay_debt} table.
 */
@Entity
@Table(name = "overstay_debt")
@NamedQueries({
    @NamedQuery(name = "OverstayDebt.findExpired",
            query = "SELECT d FROM OverstayDebt d WHERE d.status = 'PENDING' AND d.dueAt < :asOf ORDER BY d.dueAt, d.overstayDebtId"),
    @NamedQuery(name = "OverstayDebt.findOutstandingByCustomer",
            query = "SELECT d FROM OverstayDebt d LEFT JOIN d.booking b LEFT JOIN b.customer bc "
                    + "LEFT JOIN d.ticket t LEFT JOIN t.vehicleId tv LEFT JOIN tv.customerId tc "
                    + "WHERE (bc.customerId = :customerId OR tc.customerId = :customerId) "
                    + "AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED') ORDER BY d.dueAt, d.overstayDebtId")
})
@Getter
@Setter
@NoArgsConstructor
public class OverstayDebt implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "overstay_debt_id")
    private Integer overstayDebtId;

    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = true)
    private Ticket ticket;

    @Basic(optional = false)
    @Column(name = "overstay_minutes")
    private Integer overstayMinutes;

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

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Column(name = "paid_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date paidAt;

    @OneToMany(mappedBy = "overstayDebt")
    private List<Payment> payments;

    @OneToMany(mappedBy = "sourceDebt")
    private List<BlacklistEntry> blacklistEntries;

    // Transient / derived metadata (no longer stored on overstay_debt)
    @Transient
    private Integer customerId;

    @Transient
    private String customerName;

    @Transient
    private String customerEmail;

    @Transient
    private String licensePlate;

    @Transient
    private String vnpayTxnRef;

    @Transient
    private Integer blacklistId;

    public OverstayDebt(Integer overstayDebtId) {
        this.overstayDebtId = overstayDebtId;
    }

    @Transient
    public Integer getBookingId() {
        return booking != null ? booking.getBookingId() : null;
    }

    @Transient
    public void setBookingId(Integer bookingId) {
        this.booking = bookingId == null ? null : new Booking(bookingId);
    }

    @Transient
    public Integer getTicketId() {
        return ticket != null ? ticket.getTicketId() : null;
    }

    @Transient
    public void setTicketId(Integer ticketId) {
        this.ticket = ticketId == null ? null : new Ticket(ticketId);
    }

    public Integer getCustomerId() {
        if (customerId != null) {
            return customerId;
        }
        if (booking != null && booking.getCustomer() != null) {
            return booking.getCustomer().getCustomerId();
        }
        if (ticket != null && ticket.getVehicleId() != null && ticket.getVehicleId().getCustomerId() != null) {
            return ticket.getVehicleId().getCustomerId().getCustomerId();
        }
        return null;
    }

    public String getCustomerName() {
        if (customerName != null) {
            return customerName;
        }
        if (booking != null && booking.getCustomer() != null) {
            return booking.getCustomer().getName();
        }
        if (ticket != null && ticket.getVehicleId() != null && ticket.getVehicleId().getCustomerId() != null) {
            return ticket.getVehicleId().getCustomerId().getName();
        }
        return null;
    }

    public String getCustomerEmail() {
        if (customerEmail != null) {
            return customerEmail;
        }
        if (booking != null && booking.getCustomer() != null) {
            return booking.getCustomer().getEmail();
        }
        if (ticket != null && ticket.getVehicleId() != null && ticket.getVehicleId().getCustomerId() != null) {
            return ticket.getVehicleId().getCustomerId().getEmail();
        }
        return null;
    }

    public String getLicensePlate() {
        if (licensePlate != null) {
            return licensePlate;
        }
        if (booking != null && booking.getVehicle() != null) {
            return booking.getVehicle().getLicensePlate();
        }
        if (ticket != null && ticket.getVehicleId() != null) {
            return ticket.getVehicleId().getLicensePlate();
        }
        return null;
    }

    public String getVnpayTxnRef() {
        if (vnpayTxnRef != null) {
            return vnpayTxnRef;
        }
        if (payments != null) {
            for (Payment p : payments) {
                if (p.getVnpayTxnRef() != null) {
                    return p.getVnpayTxnRef();
                }
            }
        }
        return null;
    }

    public Integer getBlacklistId() {
        if (blacklistId != null) {
            return blacklistId;
        }
        if (blacklistEntries != null && !blacklistEntries.isEmpty()) {
            return blacklistEntries.get(0).getBlacklistId();
        }
        return null;
    }

    @Override
    public int hashCode() {
        return overstayDebtId != null ? overstayDebtId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof OverstayDebt)) {
            return false;
        }
        OverstayDebt other = (OverstayDebt) object;
        return !((this.overstayDebtId == null && other.overstayDebtId != null)
                || (this.overstayDebtId != null && !this.overstayDebtId.equals(other.overstayDebtId)));
    }

    @Override
    public String toString() {
        return "dto.OverstayDebt[ overstayDebtId=" + overstayDebtId + " ]";
    }
}
