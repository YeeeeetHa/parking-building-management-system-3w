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
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * JPA entity for QR card session tracking (assignment/return lifecycle).
 * Maps to the {@code dbo.QR_card_session} table.
 */
@Entity
@Table(name = "QR_card_session")
@Getter
@Setter
@NoArgsConstructor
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
