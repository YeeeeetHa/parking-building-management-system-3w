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
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Represents a parking booking reservation.
 * Stores customer details, reservation time frames, overstay penalties, and links to the specific parking slot.
 * Maps to the "Booking" database table.
 */
@Entity
@Table(name = "Booking")
@Getter
@Setter
@NoArgsConstructor
public class Booking implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the booking.
     * Maps to the "booking_id" column.
     */
    @Id
    @javax.persistence.GeneratedValue(strategy = javax.persistence.GenerationType.IDENTITY)
    @Column(name = "booking_id")
    private Integer bookingId;

    /**
     * Name of the customer making the reservation.
     * Maps to the "customer_name" column.
     */
    @Basic(optional = false)
    @Column(name = "customer_name")
    private String customerName;

    /**
     * Email address of the customer.
     * Maps to the "customer_email" column.
     */
    @Column(name = "customer_email")
    private String customerEmail;

    /**
     * License plate of the vehicle being parked.
     * Maps to the "license_plate" column.
     */
    @Basic(optional = false)
    @Column(name = "license_plate")
    private String licensePlate;

    /**
     * Expected arrival time for the reservation.
     * Maps to the "target_time" column.
     */
    @Basic(optional = false)
    @Column(name = "target_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date targetTime;

    /**
     * Actual departure time when the vehicle leaves.
     * Maps to the "departure_time" column.
     */
    @Column(name = "departure_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date departureTime;

    /**
     * Number of minutes the vehicle stayed past the reserved time.
     * Maps to the "overstay_minutes" column.
     */
    @Basic(optional = false)
    @Column(name = "overstay_minutes")
    private int overstayMinutes;

    /**
     * Financial penalty incurred for overstaying.
     * Maps to the "overstay_penalty" column.
     */
    @Basic(optional = false)
    @Column(name = "overstay_penalty")
    private BigDecimal overstayPenalty;

    /**
     * Timestamp when the booking was initially created.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Current status of the reservation (e.g., Active, Cancelled, Completed).
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * Method used for the reservation payment.
     * Maps to the "payment_method" column.
     */
    @Basic(optional = false)
    @Column(name = "payment_method")
    private String paymentMethod;

    /**
     * External transaction reference from VNPAY.
     * Maps to the "vnpay_txn_ref" column.
     */
    @Column(name = "vnpay_txn_ref")
    private String vnpayTxnRef;

    /**
     * Reason provided if the booking is cancelled.
     * Maps to the "cancellation_reason" column.
     */
    @Column(name = "cancellation_reason")
    private String cancellationReason;

    /**
     * Justification for any manual edits made to the booking.
     * Maps to the "edit_reason" column.
     */
    @Column(name = "edit_reason")
    private String editReason;

    /**
     * Source of the booking: CUSTOMER, STAFF, or WALK_IN.
     */
    @Column(name = "source_type")
    private String sourceType;

    // createdByStaffId is exposed via the @ManyToOne createdByStaff relationship below.
    // Do NOT add a second @Column mapping for created_by_staff_id here (EclipseLink-48).

    /**
     * Unique key for idempotency checks.
     */
    @Column(name = "idempotency_key")
    private String idempotencyKey;

    /**
     * The specific parking slot assigned to this booking.
     * Maps via foreign key to the "slot_id" column.
     */
    @JoinColumn(name = "slot_id", referencedColumnName = "slot_id")
    @ManyToOne(optional = false)
    private Parkingslot slotId;

    /**
     * The type of vehicle for this booking.
     * Maps via foreign key to the "vehicle_type_id" column.
     */
    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleTypeId;

    /**
     * List of refund exceptions associated with this booking.
     * Mapped by the "bookingId" field in the Refundexception entity.
     */
    @OneToMany(mappedBy = "bookingId")
    private List<Refundexception> refundexceptionList;

    /**
     * Staff who created this booking when the booking is created by staff.
     * Maps to the "created_by_staff_id" foreign key column.
     */
    @JoinColumn(name = "created_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff createdByStaff;

    /**
     * Customer account associated with this booking, if linked.
     * Maps to the "customer_id" foreign key column.
     */
    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer customer;

    /**
     * Links to the previous booking when this booking was created via reschedule.
     * Maps to the "rescheduled_from_id" self-referencing foreign key column.
     */
    @Column(name = "rescheduled_from_id")
    private Integer rescheduledFromId;

    /* ── Constructors ───────────────────────────────── */

    public Booking(Integer bookingId) {
        this.bookingId = bookingId;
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
            Staff s = new Staff();
            s.setStaffId(createdByStaffId);
            this.createdByStaff = s;
        }
    }
}
