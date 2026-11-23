package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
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

/**
 * Represents a customer feedback entry.
 * Captures complaints, suggestions, or general feedback along with staff resolution notes.
 * Maps to the "Feedback" database table.
 */
@Entity
@Table(name = "Feedback")
@Getter
@Setter
@NoArgsConstructor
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

    /* ── Constructors ───────────────────────────────── */
}
