package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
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
 * Represents a log of operations occurring in the parking facility.
 * Records vehicle entry/exit events and staff actions.
 * Maps to the "Parking_log" database table.
 */
@Entity
@Table(name = "Parking_log")
@Getter
@Setter
@NoArgsConstructor
public class Parkinglog implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the parking log entry.
     * Maps to the "log_id" column.
     */
    @Id
    @Basic(optional = false)
    @Column(name = "log_id")
    private Integer logId;

    /**
     * Description of the logged action (e.g., check-in, check-out).
     * Maps to the "action" column.
     */
    @Basic(optional = false)
    @Column(name = "action")
    private String action;

    /**
     * Timestamp of when the action occurred.
     * Maps to the "action_time" column.
     */
    @Basic(optional = false)
    @Column(name = "action_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date actionTime;

    /**
     * Identifier of the camera that recorded the event.
     * Maps to the "camera_id" column.
     */
    @Column(name = "camera_id")
    private String cameraId;

    /**
     * Additional notes related to the log entry.
     * Maps to the "note" column.
     */
    @Column(name = "note")
    private String note;

    /**
     * Reference to the staff member who processed or oversaw the action.
     * Maps via foreign key to the "staff_id" column.
     */
    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff staffId;

    /**
     * Reference to the parking ticket associated with the action.
     * Maps via foreign key to the "ticket_id" column.
     */
    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = false)
    private Ticket ticketId;

    /* ── Constructors ───────────────────────────────── */

    /* ── Getters and Setters ────────────────────────── */

}
