package dto;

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
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents a log of operations occurring in the parking facility.
 * Records vehicle entry/exit events and staff actions.
 * Maps to the "Parking_log" database table.
 */
@Entity
@Table(name = "Parking_log")
@XmlRootElement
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

    public Parkinglog() {}

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the log identifier.
     *
     * @return The log ID.
     */
    public Integer getLogId() { return logId; }

    /**
     * Sets the log identifier.
     *
     * @param logId The new log ID.
     */
    public void setLogId(Integer logId) { this.logId = logId; }

    /**
     * Retrieves the action description.
     *
     * @return The action string.
     */
    public String getAction() { return action; }

    /**
     * Sets the action description.
     *
     * @param action The new action string.
     */
    public void setAction(String action) { this.action = action; }

    /**
     * Retrieves the action timestamp.
     *
     * @return The action time.
     */
    public Date getActionTime() { return actionTime; }

    /**
     * Sets the action timestamp.
     *
     * @param actionTime The new action time.
     */
    public void setActionTime(Date actionTime) { this.actionTime = actionTime; }

    /**
     * Retrieves the recording camera identifier.
     *
     * @return The camera ID string.
     */
    public String getCameraId() { return cameraId; }

    /**
     * Sets the recording camera identifier.
     *
     * @param cameraId The new camera ID string.
     */
    public void setCameraId(String cameraId) { this.cameraId = cameraId; }

    /**
     * Retrieves any additional notes.
     *
     * @return The note string.
     */
    public String getNote() { return note; }

    /**
     * Sets the additional notes.
     *
     * @param note The new note string.
     */
    public void setNote(String note) { this.note = note; }

    /**
     * Retrieves the associated staff entity.
     *
     * @return The staff object.
     */
    public Staff getStaffId() { return staffId; }

    /**
     * Sets the associated staff entity.
     *
     * @param staffId The new staff object.
     */
    public void setStaffId(Staff staffId) { this.staffId = staffId; }

    /**
     * Retrieves the associated ticket entity.
     *
     * @return The ticket object.
     */
    public Ticket getTicketId() { return ticketId; }

    /**
     * Sets the associated ticket entity.
     *
     * @param ticketId The new ticket object.
     */
    public void setTicketId(Ticket ticketId) { this.ticketId = ticketId; }
}
