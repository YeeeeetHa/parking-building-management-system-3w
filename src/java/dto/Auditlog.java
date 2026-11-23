/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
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
 * Represents an audit log entry in the system.
 * Captures user actions, system events, and data modifications for security and tracking purposes.
 * Maps to the "Audit_log" database table.
 */
@Entity
@Table(name = "Audit_log")
@Getter
@Setter
@NoArgsConstructor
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
