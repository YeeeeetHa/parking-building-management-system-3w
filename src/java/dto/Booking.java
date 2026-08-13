package dto;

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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a parking booking reservation.
 * Stores customer details, reservation time frames, overstay penalties, and links to the specific parking slot.
 * Maps to the "Booking" database table.
 */
@Entity
@Table(name = "Booking")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Booking.findAll", query = "SELECT b FROM Booking b"),
    @NamedQuery(name = "Booking.findByBookingId", query = "SELECT b FROM Booking b WHERE b.bookingId = :bookingId")
})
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
     * Phone number of the customer.
     * Maps to the "customer_phone" column.
     */
    @Basic(optional = false)
    @Column(name = "customer_phone")
    private String customerPhone;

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

    public Booking() {
    }

    public Booking(Integer bookingId) {
        this.bookingId = bookingId;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the booking identifier.
     *
     * @return The booking ID.
     */
    public Integer getBookingId() { return bookingId; }

    /**
     * Sets the booking identifier.
     *
     * @param bookingId The new booking ID.
     */
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }

    /**
     * Retrieves the customer name.
     *
     * @return The customer name.
     */
    public String getCustomerName() { return customerName; }

    /**
     * Sets the customer name.
     *
     * @param customerName The new customer name.
     */
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    /**
     * Retrieves the customer phone number.
     *
     * @return The customer phone number.
     */
    public String getCustomerPhone() { return customerPhone; }

    /**
     * Sets the customer phone number.
     *
     * @param customerPhone The new customer phone number.
     */
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }

    /**
     * Retrieves the customer email.
     *
     * @return The customer email.
     */
    public String getCustomerEmail() { return customerEmail; }

    /**
     * Sets the customer email.
     *
     * @param customerEmail The new customer email.
     */
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    /**
     * Retrieves the vehicle license plate.
     *
     * @return The license plate string.
     */
    public String getLicensePlate() { return licensePlate; }

    /**
     * Sets the vehicle license plate.
     *
     * @param licensePlate The new license plate string.
     */
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }

    /**
     * Retrieves the targeted arrival time.
     *
     * @return The target time.
     */
    public Date getTargetTime() { return targetTime; }

    /**
     * Sets the targeted arrival time.
     *
     * @param targetTime The new target time.
     */
    public void setTargetTime(Date targetTime) { this.targetTime = targetTime; }

    /**
     * Retrieves the actual departure time.
     *
     * @return The departure time.
     */
    public Date getDepartureTime() { return departureTime; }

    /**
     * Sets the actual departure time.
     *
     * @param departureTime The new departure time.
     */
    public void setDepartureTime(Date departureTime) { this.departureTime = departureTime; }

    /**
     * Retrieves the number of overstayed minutes.
     *
     * @return The overstay duration in minutes.
     */
    public int getOverstayMinutes() { return overstayMinutes; }

    /**
     * Sets the number of overstayed minutes.
     *
     * @param overstayMinutes The new overstay duration.
     */
    public void setOverstayMinutes(int overstayMinutes) { this.overstayMinutes = overstayMinutes; }

    /**
     * Retrieves the penalty applied for overstaying.
     *
     * @return The overstay penalty amount.
     */
    public BigDecimal getOverstayPenalty() { return overstayPenalty; }

    /**
     * Sets the penalty applied for overstaying.
     *
     * @param overstayPenalty The new penalty amount.
     */
    public void setOverstayPenalty(BigDecimal overstayPenalty) { this.overstayPenalty = overstayPenalty; }

    /**
     * Retrieves the booking creation timestamp.
     *
     * @return The creation date.
     */
    public Date getCreatedAt() { return createdAt; }

    /**
     * Sets the booking creation timestamp.
     *
     * @param createdAt The new creation date.
     */
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    /**
     * Retrieves the current booking status.
     *
     * @return The booking status string.
     */
    public String getStatus() { return status; }

    /**
     * Sets the current booking status.
     *
     * @param status The new booking status string.
     */
    public void setStatus(String status) { this.status = status; }

    /**
     * Retrieves the method of payment.
     *
     * @return The payment method.
     */
    public String getPaymentMethod() { return paymentMethod; }

    /**
     * Sets the method of payment.
     *
     * @param paymentMethod The new payment method.
     */
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    /**
     * Retrieves the VNPAY transaction reference.
     *
     * @return The transaction reference.
     */
    public String getVnpayTxnRef() { return vnpayTxnRef; }

    /**
     * Sets the VNPAY transaction reference.
     *
     * @param vnpayTxnRef The new transaction reference.
     */
    public void setVnpayTxnRef(String vnpayTxnRef) { this.vnpayTxnRef = vnpayTxnRef; }

    /**
     * Retrieves the provided cancellation reason.
     *
     * @return The cancellation reason string.
     */
    public String getCancellationReason() { return cancellationReason; }

    /**
     * Sets the cancellation reason.
     *
     * @param cancellationReason The new cancellation reason string.
     */
    public void setCancellationReason(String cancellationReason) { this.cancellationReason = cancellationReason; }

    /**
     * Retrieves the justification for booking edits.
     *
     * @return The edit reason string.
     */
    public String getEditReason() { return editReason; }

    /**
     * Sets the justification for booking edits.
     *
     * @param editReason The new edit reason string.
     */
    public void setEditReason(String editReason) { this.editReason = editReason; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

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

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    /**
     * Retrieves the associated parking slot.
     *
     * @return The parking slot entity.
     */
    public Parkingslot getSlotId() { return slotId; }

    /**
     * Sets the associated parking slot.
     *
     * @param slotId The new parking slot entity.
     */
    public void setSlotId(Parkingslot slotId) { this.slotId = slotId; }

    /**
     * Retrieves the associated vehicle type.
     *
     * @return The vehicle type entity.
     */
    public Vehicletype getVehicleTypeId() { return vehicleTypeId; }

    /**
     * Sets the associated vehicle type.
     *
     * @param vehicleTypeId The new vehicle type entity.
     */
    public void setVehicleTypeId(Vehicletype vehicleTypeId) { this.vehicleTypeId = vehicleTypeId; }

    /**
     * Retrieves the list of refund exceptions.
     * Excluded from XML serialization to prevent cyclic references.
     *
     * @return The refund exceptions list.
     */
    @XmlTransient
    public List<Refundexception> getRefundexceptionList() { return refundexceptionList; }

    /**
     * Sets the list of refund exceptions.
     *
     * @param refundexceptionList The new refund exceptions list.
     */
    public void setRefundexceptionList(List<Refundexception> refundexceptionList) { this.refundexceptionList = refundexceptionList; }

    /**
     * Retrieves the staff who created this booking when created by staff.
     *
     * @return the Staff entity who created the booking, or null for public bookings
     */
    public Staff getCreatedByStaff() { return createdByStaff; }

    /**
     * Sets the staff who created this booking.
     *
     * @param createdByStaff the Staff entity to attribute creation to
     */
    public void setCreatedByStaff(Staff createdByStaff) { this.createdByStaff = createdByStaff; }

    /**
     * Retrieves the customer account associated with this booking.
     *
     * @return the Customer entity, or null if unassociated
     */
    public Customer getCustomer() { return customer; }

    /**
     * Sets the customer account associated with this booking.
     *
     * @param customer the Customer entity to link
     */
    public void setCustomer(Customer customer) { this.customer = customer; }

    /**
     * Retrieves the source booking ID when this booking is a reschedule.
     *
     * @return the rescheduled-from booking ID, or null
     */
    public Integer getRescheduledFromId() { return rescheduledFromId; }

    /**
     * Sets the source booking ID for a reschedule.
     *
     * @param rescheduledFromId the original booking's ID
     */
    public void setRescheduledFromId(Integer rescheduledFromId) { this.rescheduledFromId = rescheduledFromId; }
}
