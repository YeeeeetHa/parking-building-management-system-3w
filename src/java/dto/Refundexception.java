/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Refund_exception")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Refundexception.findAll", query = "SELECT r FROM Refundexception r"),
    @NamedQuery(name = "Refundexception.findByRefundExceptionId", query = "SELECT r FROM Refundexception r WHERE r.refundExceptionId = :refundExceptionId"),
    @NamedQuery(name = "Refundexception.findByCustomerName", query = "SELECT r FROM Refundexception r WHERE r.customerName = :customerName"),
    @NamedQuery(name = "Refundexception.findByCustomerPhone", query = "SELECT r FROM Refundexception r WHERE r.customerPhone = :customerPhone"),
    @NamedQuery(name = "Refundexception.findByCustomerEmail", query = "SELECT r FROM Refundexception r WHERE r.customerEmail = :customerEmail"),
    @NamedQuery(name = "Refundexception.findByLicensePlate", query = "SELECT r FROM Refundexception r WHERE r.licensePlate = :licensePlate"),
    @NamedQuery(name = "Refundexception.findByPaymentMethod", query = "SELECT r FROM Refundexception r WHERE r.paymentMethod = :paymentMethod"),
    @NamedQuery(name = "Refundexception.findByOriginalAmount", query = "SELECT r FROM Refundexception r WHERE r.originalAmount = :originalAmount"),
    @NamedQuery(name = "Refundexception.findByRefundAmount", query = "SELECT r FROM Refundexception r WHERE r.refundAmount = :refundAmount"),
    @NamedQuery(name = "Refundexception.findByRefundReason", query = "SELECT r FROM Refundexception r WHERE r.refundReason = :refundReason"),
    @NamedQuery(name = "Refundexception.findByExceptionType", query = "SELECT r FROM Refundexception r WHERE r.exceptionType = :exceptionType"),
    @NamedQuery(name = "Refundexception.findByStatus", query = "SELECT r FROM Refundexception r WHERE r.status = :status"),
    @NamedQuery(name = "Refundexception.findByRetryCount", query = "SELECT r FROM Refundexception r WHERE r.retryCount = :retryCount"),
    @NamedQuery(name = "Refundexception.findByStaffNote", query = "SELECT r FROM Refundexception r WHERE r.staffNote = :staffNote"),
    @NamedQuery(name = "Refundexception.findByCreatedAt", query = "SELECT r FROM Refundexception r WHERE r.createdAt = :createdAt"),
    @NamedQuery(name = "Refundexception.findByUpdatedAt", query = "SELECT r FROM Refundexception r WHERE r.updatedAt = :updatedAt"),
    @NamedQuery(name = "Refundexception.findByResolvedAt", query = "SELECT r FROM Refundexception r WHERE r.resolvedAt = :resolvedAt"),
    @NamedQuery(name = "Refundexception.findByExceptionCategory", query = "SELECT r FROM Refundexception r WHERE r.exceptionCategory = :exceptionCategory"),
    @NamedQuery(name = "Refundexception.findByTitle", query = "SELECT r FROM Refundexception r WHERE r.title = :title"),
    @NamedQuery(name = "Refundexception.findByDescription", query = "SELECT r FROM Refundexception r WHERE r.description = :description"),
    @NamedQuery(name = "Refundexception.findByReferenceType", query = "SELECT r FROM Refundexception r WHERE r.referenceType = :referenceType"),
    @NamedQuery(name = "Refundexception.findByReferenceId", query = "SELECT r FROM Refundexception r WHERE r.referenceId = :referenceId"),
    @NamedQuery(name = "Refundexception.findByPriority", query = "SELECT r FROM Refundexception r WHERE r.priority = :priority")})
public class Refundexception implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @javax.persistence.GeneratedValue(strategy = javax.persistence.GenerationType.IDENTITY)
    @Column(name = "refund_exception_id")
    private Integer refundExceptionId;
    @Column(name = "customer_name")
    private String customerName;
    @Column(name = "customer_phone")
    private String customerPhone;
    @Column(name = "customer_email")
    private String customerEmail;
    @Column(name = "license_plate")
    private String licensePlate;
    @Column(name = "payment_method")
    private String paymentMethod;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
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

    public Refundexception() {
    }

    public Refundexception(Integer refundExceptionId) {
        this.refundExceptionId = refundExceptionId;
    }

    public Refundexception(Integer refundExceptionId, BigDecimal originalAmount, BigDecimal refundAmount, String exceptionType, String status, int retryCount, Date createdAt, Date updatedAt, String exceptionCategory, String priority) {
        this.refundExceptionId = refundExceptionId;
        this.originalAmount = originalAmount;
        this.refundAmount = refundAmount;
        this.exceptionType = exceptionType;
        this.status = status;
        this.retryCount = retryCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.exceptionCategory = exceptionCategory;
        this.priority = priority;
    }

    public Integer getRefundExceptionId() {
        return refundExceptionId;
    }

    public void setRefundExceptionId(Integer refundExceptionId) {
        this.refundExceptionId = refundExceptionId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public void setLicensePlate(String licensePlate) {
        this.licensePlate = licensePlate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public BigDecimal getOriginalAmount() {
        return originalAmount;
    }

    public void setOriginalAmount(BigDecimal originalAmount) {
        this.originalAmount = originalAmount;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(BigDecimal refundAmount) {
        this.refundAmount = refundAmount;
    }

    public String getRefundReason() {
        return refundReason;
    }

    public void setRefundReason(String refundReason) {
        this.refundReason = refundReason;
    }

    public String getExceptionType() {
        return exceptionType;
    }

    public void setExceptionType(String exceptionType) {
        this.exceptionType = exceptionType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public String getStaffNote() {
        return staffNote;
    }

    public void setStaffNote(String staffNote) {
        this.staffNote = staffNote;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Date getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Date resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public String getExceptionCategory() {
        return exceptionCategory;
    }

    public void setExceptionCategory(String exceptionCategory) {
        this.exceptionCategory = exceptionCategory;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public void setReferenceType(String referenceType) {
        this.referenceType = referenceType;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public Booking getBookingId() {
        return bookingId;
    }

    public void setBookingId(Booking bookingId) {
        this.bookingId = bookingId;
    }

    public Payment getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Payment paymentId) {
        this.paymentId = paymentId;
    }

    public Staff getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Staff createdBy) {
        this.createdBy = createdBy;
    }

    public Staff getHandledBy() {
        return handledBy;
    }

    public void setHandledBy(Staff handledBy) {
        this.handledBy = handledBy;
    }

    public Ticket getTicketId() {
        return ticketId;
    }

    public void setTicketId(Ticket ticketId) {
        this.ticketId = ticketId;
    }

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
