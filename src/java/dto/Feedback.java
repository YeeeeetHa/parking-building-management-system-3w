package dto;

import java.io.Serializable;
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
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents a customer feedback entry.
 * Captures complaints, suggestions, or general feedback along with staff resolution notes.
 * Maps to the "Feedback" database table.
 */
@Entity
@Table(name = "Feedback")
@XmlRootElement
public class Feedback implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the feedback entry.
     * Maps to the "feedback_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "feedback_id")
    private Integer feedbackId;

    /**
     * Name of the customer submitting the feedback.
     * Maps to the "customer_name" column.
     */
    @Basic(optional = false)
    @Column(name = "customer_name")
    private String customerName;

    /**
     * Phone number of the submitting customer.
     * Maps to the "phone" column.
     */
    @Basic(optional = false)
    @Column(name = "phone")
    private String phone;

    /**
     * Email address of the submitting customer.
     * Maps to the "email" column.
     */
    @Column(name = "email")
    private String email;

    /**
     * License plate associated with the feedback.
     * Maps to the "license_plate" column.
     */
    @Basic(optional = false)
    @Column(name = "license_plate")
    private String licensePlate;

    /**
     * Classification of the feedback (e.g., complaint, compliment).
     * Maps to the "feedback_type" column.
     */
    @Basic(optional = false)
    @Column(name = "feedback_type")
    private String feedbackType;

    /**
     * The actual text content of the feedback message.
     * Maps to the "content" column.
     */
    @Basic(optional = false)
    @Column(name = "content")
    private String content;

    /**
     * Timestamp indicating when the feedback was submitted.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Current state of the feedback review process.
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * Notes provided by staff members upon reviewing the feedback.
     * Maps to the "staff_note" column.
     */
    @Column(name = "staff_note")
    private String staffNote;

    /**
     * Severity level for the feedback.
     * One of: Low, Medium, High, Critical.
     */
    @Column(name = "severity")
    private String severity;

    /**
     * Staff who handled or is handling this feedback.
     * Maps to the "handled_by_staff_id" foreign key column.
     */
    @JoinColumn(name = "handled_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff handledBy;

    /**
     * Customer account associated with this feedback, if submitted by a registered customer.
     * Maps to the "customer_id" foreign key column.
     */
    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer customer;

    /**
     * Timestamp when the feedback was resolved.
     */
    @Column(name = "resolved_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date resolvedAt;

    /**
     * Timestamp when the feedback entry was last updated.
     */
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    /**
     * Transient list of file attachments associated with this feedback.
     * Not persisted directly — loaded separately by FeedbackAttachmentJpaController.
     */
    @Transient
    private List<FeedbackAttachment> attachments;

    /* ── Constructors ───────────────────────────────── */

    public Feedback() {}

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the feedback identifier.
     *
     * @return The feedback ID.
     */
    public Integer getFeedbackId() { return feedbackId; }

    /**
     * Sets the feedback identifier.
     *
     * @param feedbackId The new feedback ID.
     */
    public void setFeedbackId(Integer feedbackId) { this.feedbackId = feedbackId; }

    /**
     * Retrieves the customer's name.
     *
     * @return The customer name.
     */
    public String getCustomerName() { return customerName; }

    /**
     * Sets the customer's name.
     *
     * @param customerName The new customer name.
     */
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    /**
     * Retrieves the customer's phone number.
     *
     * @return The phone number string.
     */
    public String getPhone() { return phone; }

    /**
     * Sets the customer's phone number.
     *
     * @param phone The new phone number string.
     */
    public void setPhone(String phone) { this.phone = phone; }

    /**
     * Retrieves the customer's email address.
     *
     * @return The email string.
     */
    public String getEmail() { return email; }

    /**
     * Sets the customer's email address.
     *
     * @param email The new email string.
     */
    public void setEmail(String email) { this.email = email; }

    /**
     * Retrieves the associated license plate.
     *
     * @return The license plate string.
     */
    public String getLicensePlate() { return licensePlate; }

    /**
     * Sets the associated license plate.
     *
     * @param licensePlate The new license plate string.
     */
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }

    /**
     * Retrieves the type or category of the feedback.
     *
     * @return The feedback type string.
     */
    public String getFeedbackType() { return feedbackType; }

    /**
     * Sets the type or category of the feedback.
     *
     * @param feedbackType The new feedback type string.
     */
    public void setFeedbackType(String feedbackType) { this.feedbackType = feedbackType; }

    /**
     * Retrieves the feedback message content.
     *
     * @return The content string.
     */
    public String getContent() { return content; }

    /**
     * Sets the feedback message content.
     *
     * @param content The new content string.
     */
    public void setContent(String content) { this.content = content; }

    /**
     * Retrieves the submission timestamp.
     *
     * @return The creation date.
     */
    public Date getCreatedAt() { return createdAt; }

    /**
     * Sets the submission timestamp.
     *
     * @param createdAt The new creation date.
     */
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    /**
     * Retrieves the current processing status.
     *
     * @return The status string.
     */
    public String getStatus() { return status; }

    /**
     * Sets the current processing status.
     *
     * @param status The new status string.
     */
    public void setStatus(String status) { this.status = status; }

    /**
     * Retrieves the staff review notes.
     *
     * @return The staff note string.
     */
    public String getStaffNote() { return staffNote; }

    /**
     * Sets the staff review notes.
     *
     * @param staffNote The new staff note string.
     */
    public void setStaffNote(String staffNote) { this.staffNote = staffNote; }

    /**
     * Retrieves the feedback severity.
     *
     * @return the severity string (Low, Medium, High, Critical)
     */
    public String getSeverity() { return severity; }

    /**
     * Sets the feedback severity.
     *
     * @param severity the severity string
     */
    public void setSeverity(String severity) { this.severity = severity; }

    /**
     * Retrieves the staff handling this feedback.
     *
     * @return the Staff entity or null if none assigned
     */
    public Staff getHandledBy() { return handledBy; }

    /**
     * Sets the staff handling this feedback.
     *
     * @param handledBy the Staff entity who handles the feedback
     */
    public void setHandledBy(Staff handledBy) { this.handledBy = handledBy; }

    /**
     * Retrieves the resolved timestamp.
     *
     * @return the resolvedAt Date or null
     */
    public Date getResolvedAt() { return resolvedAt; }

    /**
     * Sets the resolved timestamp.
     *
     * @param resolvedAt the resolution Date
     */
    public void setResolvedAt(Date resolvedAt) { this.resolvedAt = resolvedAt; }

    /**
     * Retrieves the last-updated timestamp for this feedback.
     *
     * @return the updatedAt Date or null
     */
    public Date getUpdatedAt() { return updatedAt; }

    /**
     * Sets the last-updated timestamp for this feedback.
     *
     * @param updatedAt the updated Date
     */
    public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

    /**
     * Retrieves the transient list of file attachments associated with this feedback.
     *
     * @return the list of FeedbackAttachment entities, or null
     */
    public List<FeedbackAttachment> getAttachments() { return attachments; }

    /**
     * Sets the transient list of file attachments for this feedback.
     *
     * @param attachments the list of FeedbackAttachment entities
     */
    public void setAttachments(List<FeedbackAttachment> attachments) { this.attachments = attachments; }

    /**
     * Retrieves the customer account associated with this feedback.
     *
     * @return the Customer entity or null
     */
    public Customer getCustomer() { return customer; }

    /**
     * Sets the customer account associated with this feedback.
     *
     * @param customer the Customer entity
     */
    public void setCustomer(Customer customer) { this.customer = customer; }
}
