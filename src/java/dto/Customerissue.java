package dto;

import java.io.Serializable;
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
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents a customer-reported operational issue tied to a booking, monthly
 * pass, or active parking session.
 *
 * <p>Maps to the "Customer_issue" database table. This is intentionally a
 * separate domain from {@link Feedback}: issues are anchored to a concrete
 * booking/pass and are actionable by staff/attendants, whereas feedback is
 * free-form and low time-sensitivity.</p>
 */
@Entity
@Table(name = "Customer_issue")
@XmlRootElement
public class Customerissue implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the customer issue.
     * Maps to the "customer_issue_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "customer_issue_id")
    private Integer customerIssueId;

    /**
     * Customer account that reported the issue.
     * Maps to the "customer_id" foreign key column.
     */
    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = false)
    private Customer customer;

    /**
     * Optional linked booking.
     * Maps to the "booking_id" foreign key column.
     */
    @JoinColumn(name = "booking_id", referencedColumnName = "booking_id")
    @ManyToOne(optional = true)
    private Booking booking;

    /**
     * Optional linked monthly pass.
     * Maps to the "pass_id" foreign key column.
     */
    @JoinColumn(name = "pass_id", referencedColumnName = "pass_id")
    @ManyToOne(optional = true)
    private MonthlyPass pass;

    /**
     * Optional linked parking ticket (filled when a session is active).
     * Maps to the "ticket_id" foreign key column.
     */
    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = true)
    private Ticket ticket;

    /**
     * Operational issue category (e.g. forgot_slot, lost_ticket, vehicle_damage).
     * Maps to the "issue_type" column.
     */
    @Basic(optional = false)
    @Column(name = "issue_type")
    private String issueType;

    /**
     * Free-form description of the issue.
     * Maps to the "description" column.
     */
    @Column(name = "description")
    private String description;

    /**
     * Workflow status: open, in_progress, resolved, closed, escalated.
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * Priority: low, medium, high, critical.
     * Maps to the "priority" column.
     */
    @Basic(optional = false)
    @Column(name = "priority")
    private String priority;

    /**
     * Customer-visible response from staff (e.g. "your car is at A-12").
     * Maps to the "staff_response" column.
     */
    @Column(name = "staff_response")
    private String staffResponse;

    /**
     * Internal staff-only note.
     * Maps to the "staff_note" column.
     */
    @Column(name = "staff_note")
    private String staffNote;

    /**
     * Action the staff member performed when closing the issue:
     * relocate, checkout, or reject.
     * Maps to the "staff_action" column.
     */
    @Column(name = "staff_action")
    private String staffAction;

    /**
     * Staff member who handled the issue.
     * Maps to the "handled_by_staff_id" foreign key column.
     */
    @JoinColumn(name = "handled_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff handledBy;

    /**
     * Timestamp when the issue was created.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Timestamp when the issue was last updated.
     * Maps to the "updated_at" column.
     */
    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    /**
     * Timestamp when the issue was resolved.
     * Maps to the "resolved_at" column.
     */
    @Column(name = "resolved_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date resolvedAt;

    /* ── Constructors ───────────────────────────────── */

    public Customerissue() {}

    public Customerissue(Integer customerIssueId) {
        this.customerIssueId = customerIssueId;
    }

    /* ── Getters and Setters ────────────────────────── */

    public Integer getCustomerIssueId() { return customerIssueId; }
    public void setCustomerIssueId(Integer customerIssueId) { this.customerIssueId = customerIssueId; }

    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }

    public Booking getBooking() { return booking; }
    public void setBooking(Booking booking) { this.booking = booking; }

    public MonthlyPass getPass() { return pass; }
    public void setPass(MonthlyPass pass) { this.pass = pass; }

    public Ticket getTicket() { return ticket; }
    public void setTicket(Ticket ticket) { this.ticket = ticket; }

    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getStaffResponse() { return staffResponse; }
    public void setStaffResponse(String staffResponse) { this.staffResponse = staffResponse; }

    public String getStaffNote() { return staffNote; }
    public void setStaffNote(String staffNote) { this.staffNote = staffNote; }

    public String getStaffAction() { return staffAction; }
    public void setStaffAction(String staffAction) { this.staffAction = staffAction; }

    public Staff getHandledBy() { return handledBy; }
    public void setHandledBy(Staff handledBy) { this.handledBy = handledBy; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    public Date getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

    public Date getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Date resolvedAt) { this.resolvedAt = resolvedAt; }
}
