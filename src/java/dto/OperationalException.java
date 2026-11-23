package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;

/**
 * Operational exception / refund authorization entity.
 * Maps to the {@code operational_exception} table.
 */
@Entity
@Table(name = "operational_exception")
@Getter
@Setter
@NoArgsConstructor
public class OperationalException implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "exception_id")
    private Integer exceptionId;

    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = true)
    private Ticket ticket;

    @JoinColumn(name = "payment_id", referencedColumnName = "payment_id")
    @ManyToOne(optional = true)
    private Payment payment;

    @Basic(optional = false)
    @Column(name = "exception_category")
    private String exceptionCategory = "REFUND";

    @Basic(optional = false)
    @Column(name = "exception_type")
    private String exceptionType;

    @Column(name = "title")
    private String title;

    @Column(name = "description")
    private String description;

    @Basic(optional = false)
    @Column(name = "original_amount")
    private BigDecimal originalAmount = BigDecimal.ZERO;

    @Basic(optional = false)
    @Column(name = "refund_amount")
    private BigDecimal refundAmount = BigDecimal.ZERO;

    @Column(name = "refund_reason")
    private String refundReason;

    @Basic(optional = false)
    @Column(name = "priority")
    private String priority = "MEDIUM";

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "PENDING_REVIEW";

    @Basic(optional = false)
    @Column(name = "retry_count")
    private Integer retryCount = 0;

    @Column(name = "staff_note")
    private String staffNote;

    @JoinColumn(name = "created_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff createdByStaff;

    @JoinColumn(name = "handled_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff handledByStaff;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    @Column(name = "resolved_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date resolvedAt;

    // Derived or transient metadata for UI / API serialization
    @Transient
    private String customerName;

    @Transient
    private String customerEmail;

    @Transient
    private String licensePlate;

    @Transient
    private String paymentMethod;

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
        return extractFromDescription("^(?i)Customer\\s+(.+?)\\s+\\(ID:");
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
        return extractFromDescription("(?i)\\bemail:\\s*([^\\s,)]+@[^\\s,)]+)");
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
        if (title != null && title.contains(": ")) {
            String candidate = title.substring(title.lastIndexOf(": ") + 2).trim();
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        return extractFromDescription("(?i)\\bplate\\s+([A-Z0-9._-]+)");
    }

    private String extractFromDescription(String regex) {
        if (description == null || description.isEmpty()) {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(description);
        return m.find() ? m.group(1).trim() : null;
    }

    public String getPaymentMethod() {
        if (paymentMethod != null) {
            return paymentMethod;
        }
        if (payment != null && payment.getPaymentMethodId() != null) {
            return payment.getPaymentMethodId().getMethodName();
        }
        return null;
    }

    @Override
    public int hashCode() {
        return exceptionId != null ? exceptionId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof OperationalException)) {
            return false;
        }
        OperationalException other = (OperationalException) object;
        return !((this.exceptionId == null && other.exceptionId != null)
                || (this.exceptionId != null && !this.exceptionId.equals(other.exceptionId)));
    }

    @Override
    public String toString() {
        return "dto.OperationalException[ exceptionId=" + exceptionId + " ]";
    }
}
