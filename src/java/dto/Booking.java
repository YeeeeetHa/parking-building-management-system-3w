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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;

/**
 * Represents a parking booking reservation.
 * Maps to the {@code booking} table.
 */
@Entity
@Table(name = "booking")
@Getter
@Setter
@NoArgsConstructor
public class Booking implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "booking_id")
    private Integer bookingId;

    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = false)
    private Customer customer;

    @JoinColumn(name = "vehicle_id", referencedColumnName = "vehicle_id")
    @ManyToOne(optional = false)
    private Vehicle vehicle;

    @JoinColumn(name = "slot_id", referencedColumnName = "slot_id")
    @ManyToOne(optional = false)
    private Parkingslot slotId;

    @Basic(optional = false)
    @Column(name = "source_type")
    private String sourceType = "CUSTOMER";

    @JoinColumn(name = "created_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff createdByStaff;

    @Column(name = "rescheduled_from_id")
    private Integer rescheduledFromId;

    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Basic(optional = false)
    @Column(name = "target_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date targetTime;

    @Column(name = "departure_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date departureTime;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Column(name = "edit_reason")
    private String editReason;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @OneToMany(mappedBy = "booking")
    private List<OperationalException> operationalExceptionList;

    @OneToMany(mappedBy = "booking")
    private List<Ticket> ticketList;

    @OneToMany(mappedBy = "booking")
    private List<Payment> paymentList;

    // Transient / derived properties for creation DTO payloads and view hydration
    @Transient
    private String customerName;

    @Transient
    private String customerEmail;

    @Transient
    private String licensePlate;

    @Transient
    private Vehicletype vehicleTypeId;

    @Transient
    private String paymentMethod;

    @Transient
    private String vnpayTxnRef;

    @Transient
    private Integer overstayMinutes;

    @Transient
    private BigDecimal overstayPenalty;

    public Booking(Integer bookingId) {
        this.bookingId = bookingId;
    }

    public String getCustomerName() {
        if (customerName != null) {
            return customerName;
        }
        return customer != null ? customer.getName() : null;
    }

    public String getCustomerEmail() {
        if (customerEmail != null) {
            return customerEmail;
        }
        return customer != null ? customer.getEmail() : null;
    }

    public String getLicensePlate() {
        if (licensePlate != null) {
            return licensePlate;
        }
        return vehicle != null ? vehicle.getLicensePlate() : null;
    }

    public Vehicletype getVehicleTypeId() {
        if (vehicleTypeId != null) {
            return vehicleTypeId;
        }
        return vehicle != null ? vehicle.getVehicleTypeId() : null;
    }

    public int getOverstayMinutes() {
        return overstayMinutes != null ? overstayMinutes.intValue() : 0;
    }

    public void setOverstayMinutes(int overstayMinutes) {
        this.overstayMinutes = Integer.valueOf(overstayMinutes);
    }

    public void setOverstayMinutes(Integer overstayMinutes) {
        this.overstayMinutes = overstayMinutes;
    }

    public BigDecimal getOverstayPenalty() {
        return overstayPenalty != null ? overstayPenalty : BigDecimal.ZERO;
    }

    public String getPaymentMethod() {
        if (paymentMethod != null) {
            return paymentMethod;
        }
        if (paymentList != null) {
            for (Payment p : paymentList) {
                if ("CHARGE".equalsIgnoreCase(p.getTransactionType()) && p.getPaymentMethodId() != null) {
                    return p.getPaymentMethodId().getMethodName();
                }
            }
        }
        return null;
    }

    public String getVnpayTxnRef() {
        if (vnpayTxnRef != null) {
            return vnpayTxnRef;
        }
        if (paymentList != null) {
            for (Payment p : paymentList) {
                if (p.getVnpayTxnRef() != null) {
                    return p.getVnpayTxnRef();
                }
            }
        }
        return null;
    }

    /** Convenience accessor — returns the integer PK of the creating staff, or null. */
    public Integer getCreatedByStaffId() {
        return createdByStaff != null ? createdByStaff.getStaffId() : null;
    }

    /** Convenience mutator — prefer setCreatedByStaff(Staff) when an entity is available. */
    public void setCreatedByStaffId(Integer createdByStaffId) {
        if (createdByStaffId == null) {
            this.createdByStaff = null;
        } else if (this.createdByStaff == null || !createdByStaffId.equals(this.createdByStaff.getStaffId())) {
            this.createdByStaff = new Staff(createdByStaffId);
        }
    }

    @Override
    public int hashCode() {
        return bookingId != null ? bookingId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Booking)) {
            return false;
        }
        Booking other = (Booking) object;
        return !((this.bookingId == null && other.bookingId != null)
                || (this.bookingId != null && !this.bookingId.equals(other.bookingId)));
    }

    @Override
    public String toString() {
        return "dto.Booking[ bookingId=" + bookingId + " ]";
    }
}
