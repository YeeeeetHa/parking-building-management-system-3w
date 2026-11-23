/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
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
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Refund_exception")
@Getter
@Setter
@NoArgsConstructor
public class Refundexception implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @javax.persistence.GeneratedValue(strategy = javax.persistence.GenerationType.IDENTITY)
    @Column(name = "refund_exception_id")
    private Integer refundExceptionId;
    @Column(name = "customer_name")
    private String customerName;
    @Column(name = "customer_email")
    private String customerEmail;
    @Column(name = "license_plate")
    private String licensePlate;
    @Column(name = "payment_method")
    private String paymentMethod;
    @Basic(optional = false)
    @Column(name = "original_amount")
    private BigDecimal originalAmount;
    @Basic(optional = false)
    @Column(name = "refund_amount")
    private BigDecimal refundAmount;
    @Column(name = "refund_reason")
    private String refundReason;
    @Basic(optional = false)
    @Column(name = "exception_type")
    private String exceptionType;
    @Basic(optional = false)
    @Column(name = "status")
    private String status;
    @Basic(optional = false)
    @Column(name = "retry_count")
    private int retryCount;
    @Column(name = "staff_note")
    private String staffNote;
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;
    @Column(name = "resolved_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date resolvedAt;
    @Basic(optional = false)
    @Column(name = "exception_category")
    private String exceptionCategory;
    @Column(name = "title")
    private String title;
    @Column(name = "description")
    private String description;
    @Column(name = "reference_type")
    private String referenceType;
    @Column(name = "reference_id")
    private String referenceId;
    @Basic(optional = false)
    @Column(name = "priority")
    private String priority;
    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne
    private Booking bookingId;
    @JoinColumn(name = "payment_id", referencedColumnName = "payment_id")
    @ManyToOne
    private Payment paymentId;
    @JoinColumn(name = "created_by", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff createdBy;
    @JoinColumn(name = "handled_by", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff handledBy;
    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne
    private Ticket ticketId;

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (refundExceptionId != null ? refundExceptionId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Refundexception)) {
            return false;
        }
        Refundexception other = (Refundexception) object;
        if ((this.refundExceptionId == null && other.refundExceptionId != null) || (this.refundExceptionId != null && !this.refundExceptionId.equals(other.refundExceptionId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Refundexception[ refundExceptionId=" + refundExceptionId + " ]";
    }
    
}
