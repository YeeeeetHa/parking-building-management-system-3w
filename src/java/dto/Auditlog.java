/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents an audit log entry in the system.
 * Captures user actions, system events, and data modifications for security and tracking purposes.
 * Maps to the "Audit_log" database table.
 */
@Entity
@Table(name = "Audit_log")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Auditlog.findAll", query = "SELECT a FROM Auditlog a"),
    @NamedQuery(name = "Auditlog.findByAuditId", query = "SELECT a FROM Auditlog a WHERE a.auditId = :auditId"),
    @NamedQuery(name = "Auditlog.findByAction", query = "SELECT a FROM Auditlog a WHERE a.action = :action"),
    @NamedQuery(name = "Auditlog.findByTargetType", query = "SELECT a FROM Auditlog a WHERE a.targetType = :targetType"),
    @NamedQuery(name = "Auditlog.findByTargetId", query = "SELECT a FROM Auditlog a WHERE a.targetId = :targetId"),
    @NamedQuery(name = "Auditlog.findByDetail", query = "SELECT a FROM Auditlog a WHERE a.detail = :detail"),
    @NamedQuery(name = "Auditlog.findByCreatedAt", query = "SELECT a FROM Auditlog a WHERE a.createdAt = :createdAt")})
public class Auditlog implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the audit log entry.
     * Maps to the "audit_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "audit_id")
    private Integer auditId;

    /**
     * Description of the action performed.
     * Maps to the "action" column.
     */
    @Basic(optional = false)
    @Column(name = "action")
    private String action;

    /**
     * Type of the entity targeted by the action.
     * Maps to the "target_type" column.
     */
    @Column(name = "target_type")
    private String targetType;

    /**
     * Identifier of the target entity.
     * Maps to the "target_id" column.
     */
    @Column(name = "target_id")
    private String targetId;

    /**
     * Additional details or payload concerning the event.
     * Maps to the "detail" column.
     */
    @Column(name = "detail")
    private String detail;

    /**
     * Timestamp indicating when the audit event occurred.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Reference to the staff member who initiated the action.
     * Maps via foreign key to the "staff_id" column.
     */
    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff staffId;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Default constructor for creating an empty Auditlog instance.
     */
    public Auditlog() {
    }

    /**
     * Constructor for creating an Auditlog instance with a specific ID.
     *
     * @param auditId Unique identifier of the audit log.
     */
    public Auditlog(Integer auditId) {
        this.auditId = auditId;
    }

    /**
     * Constructor for initializing mandatory fields of the Auditlog.
     *
     * @param auditId Unique identifier of the audit log.
     * @param action Description of the action.
     * @param createdAt Timestamp of the event.
     */
    public Auditlog(Integer auditId, String action, Date createdAt) {
        this.auditId = auditId;
        this.action = action;
        this.createdAt = createdAt;
    }

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the audit log identifier.
     *
     * @return The audit log ID.
     */
    public Integer getAuditId() {
        return auditId;
    }

    /**
     * Sets the audit log identifier.
     *
     * @param auditId The new audit log ID.
     */
    public void setAuditId(Integer auditId) {
        this.auditId = auditId;
    }

    /**
     * Retrieves the action description.
     *
     * @return The action description.
     */
    public String getAction() {
        return action;
    }

    /**
     * Sets the action description.
     *
     * @param action The new action description.
     */
    public void setAction(String action) {
        this.action = action;
    }

    /**
     * Retrieves the target entity type.
     *
     * @return The target type.
     */
    public String getTargetType() {
        return targetType;
    }

    /**
     * Sets the target entity type.
     *
     * @param targetType The new target type.
     */
    public void setTargetType(String targetType) {
        this.targetType = targetType;
    }

    /**
     * Retrieves the target entity identifier.
     *
     * @return The target identifier.
     */
    public String getTargetId() {
        return targetId;
    }

    /**
     * Sets the target entity identifier.
     *
     * @param targetId The new target identifier.
     */
    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    /**
     * Retrieves additional details regarding the action.
     *
     * @return The action details.
     */
    public String getDetail() {
        return detail;
    }

    /**
     * Sets additional details regarding the action.
     *
     * @param detail The new action details.
     */
    public void setDetail(String detail) {
        this.detail = detail;
    }

    /**
     * Retrieves the timestamp of the event.
     *
     * @return The event timestamp.
     */
    public Date getCreatedAt() {
        return createdAt;
    }

    /**
     * Sets the timestamp of the event.
     *
     * @param createdAt The new event timestamp.
     */
    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Retrieves the staff member associated with the event.
     *
     * @return The staff reference.
     */
    public Staff getStaffId() {
        return staffId;
    }

    /**
     * Sets the staff member associated with the event.
     *
     * @param staffId The new staff reference.
     */
    public void setStaffId(Staff staffId) {
        this.staffId = staffId;
    }

    /* ── Overrides ──────────────────────────────────── */

    /**
     * Calculates the hash code based on the audit ID.
     *
     * @return The computed hash code.
     */
    @Override
    public int hashCode() {
        int hash = 0;
        hash += (auditId != null ? auditId.hashCode() : 0);
        return hash;
    }

    /**
     * Compares this instance with another object for equality based on the audit ID.
     *
     * @param object The object to compare against.
     * @return True if both objects represent the same database row, false otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Auditlog)) {
            return false;
        }
        Auditlog other = (Auditlog) object;
        if ((this.auditId == null && other.auditId != null) || (this.auditId != null && !this.auditId.equals(other.auditId))) {
            return false;
        }
        return true;
    }

    /**
     * Returns a string representation of the audit log entry.
     *
     * @return A formatted string containing the audit ID.
     */
    @Override
    public String toString() {
        return "dto.Auditlog[ auditId=" + auditId + " ]";
    }
}
