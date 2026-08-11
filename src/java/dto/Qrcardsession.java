package dto;

import java.io.Serializable;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * JPA entity for QR card session tracking (assignment/return lifecycle).
 * Maps to the {@code dbo.QR_card_session} table.
 */
@Entity
@Table(name = "QR_card_session")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Qrcardsession.findAll", query = "SELECT q FROM Qrcardsession q"),
    @NamedQuery(name = "Qrcardsession.findBySessionId", query = "SELECT q FROM Qrcardsession q WHERE q.sessionId = :sessionId"),
    @NamedQuery(name = "Qrcardsession.findByCardId", query = "SELECT q FROM Qrcardsession q WHERE q.cardId = :cardId"),
    @NamedQuery(name = "Qrcardsession.findByTicketId", query = "SELECT q FROM Qrcardsession q WHERE q.ticketId = :ticketId"),
    @NamedQuery(name = "Qrcardsession.findByStatus", query = "SELECT q FROM Qrcardsession q WHERE q.status = :status")
})
public class Qrcardsession implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "session_id")
    private Integer sessionId;

    @Basic(optional = false)
    @Column(name = "card_id")
    private int cardId;

    @Basic(optional = false)
    @Column(name = "ticket_id")
    private int ticketId;

    @Basic(optional = false)
    @Column(name = "assigned_by_staff_id")
    private int assignedByStaffId;

    @Basic(optional = false)
    @Column(name = "assigned_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date assignedAt;

    @Column(name = "returned_by_staff_id")
    private Integer returnedByStaffId;

    @Column(name = "returned_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date returnedAt;

    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    public Qrcardsession() {
    }

    public Qrcardsession(Integer sessionId) {
        this.sessionId = sessionId;
    }

    public Integer getSessionId() { return sessionId; }
    public void setSessionId(Integer sessionId) { this.sessionId = sessionId; }

    public int getCardId() { return cardId; }
    public void setCardId(int cardId) { this.cardId = cardId; }

    public int getTicketId() { return ticketId; }
    public void setTicketId(int ticketId) { this.ticketId = ticketId; }

    public int getAssignedByStaffId() { return assignedByStaffId; }
    public void setAssignedByStaffId(int assignedByStaffId) { this.assignedByStaffId = assignedByStaffId; }

    public Date getAssignedAt() { return assignedAt; }
    public void setAssignedAt(Date assignedAt) { this.assignedAt = assignedAt; }

    public Integer getReturnedByStaffId() { return returnedByStaffId; }
    public void setReturnedByStaffId(Integer returnedByStaffId) { this.returnedByStaffId = returnedByStaffId; }

    public Date getReturnedAt() { return returnedAt; }
    public void setReturnedAt(Date returnedAt) { this.returnedAt = returnedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (sessionId != null ? sessionId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Qrcardsession)) return false;
        Qrcardsession other = (Qrcardsession) object;
        return (this.sessionId != null || other.sessionId == null)
                && (this.sessionId == null || this.sessionId.equals(other.sessionId));
    }

    @Override
    public String toString() {
        return "dto.Qrcardsession[ sessionId=" + sessionId + " ]";
    }
}
