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
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;

/**
 * Parking gate ticket / session entity.
 * Maps to the {@code ticket} table.
 */
@Entity
@Table(name = "ticket")
@Getter
@Setter
@NoArgsConstructor
public class Ticket implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "ticket_id")
    private Integer ticketId;

    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    @JoinColumn(name = "vehicle_id", referencedColumnName = "vehicle_id")
    @ManyToOne(optional = false)
    private Vehicle vehicleId;

    @JoinColumn(name = "monthly_pass_id", referencedColumnName = "pass_id")
    @ManyToOne(optional = true)
    private MonthlyPass monthlyPass;

    @Basic(optional = false)
    @Column(name = "ticket_type")
    private String ticketType = "BOOKING";

    @Column(name = "ticket_code")
    private String ticketCode;

    @Column(name = "qr_code")
    private String qrCode;

    @Column(name = "guest_claim_token")
    private String guestClaimToken;

    @Column(name = "entry_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date entryTime;

    @Column(name = "expected_check_out_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date expectedCheckOutAt;

    @Column(name = "check_out_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date checkOutTime;

    @JoinColumn(name = "check_in_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff checkInByStaff;

    @JoinColumn(name = "check_out_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff checkOutByStaff;

    @Column(name = "entry_image_url")
    private String entryImageUrl;

    @Column(name = "face_image_path")
    private String faceImagePath;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Column(name = "note")
    private String note;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "ticketId")
    private List<Parkinglog> parkinglogList;

    @OneToMany(mappedBy = "ticket")
    private List<OperationalException> operationalExceptionList;

    @OneToMany(mappedBy = "ticket")
    private List<Payment> paymentList;

    public Ticket(Integer ticketId) {
        this.ticketId = ticketId;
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
    public Payment getPayment() {
        if (paymentList == null || paymentList.isEmpty()) {
            return null;
        }
        for (Payment p : paymentList) {
            if ("CHARGE".equalsIgnoreCase(p.getTransactionType())) {
                return p;
            }
        }
        return paymentList.get(0);
    }

    @Override
    public int hashCode() {
        return ticketId != null ? ticketId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Ticket)) {
            return false;
        }
        Ticket other = (Ticket) object;
        return !((this.ticketId == null && other.ticketId != null)
                || (this.ticketId != null && !this.ticketId.equals(other.ticketId)));
    }

    @Override
    public String toString() {
        return "dto.Ticket[ ticketId=" + ticketId + " ]";
    }
}
