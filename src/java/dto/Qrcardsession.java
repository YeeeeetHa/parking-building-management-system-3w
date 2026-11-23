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
 * JPA entity for QR card session tracking (assignment/return lifecycle).
 * Maps to the {@code qr_card_session} table.
 */
@Entity
@Table(name = "qr_card_session")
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

    @JoinColumn(name = "card_id", referencedColumnName = "card_id")
    @ManyToOne(optional = false)
    private Qrcard card;

    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = false)
    private Ticket ticket;

    @JoinColumn(name = "assigned_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff assignedByStaff;

    @Basic(optional = false)
    @Column(name = "assigned_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date assignedAt = new Date();

    @JoinColumn(name = "returned_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff returnedByStaff;

    @Column(name = "returned_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date returnedAt;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Override
    public int hashCode() {
        return sessionId != null ? sessionId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Qrcardsession)) {
            return false;
        }
        Qrcardsession other = (Qrcardsession) object;
        return !((this.sessionId == null && other.sessionId != null)
                || (this.sessionId != null && !this.sessionId.equals(other.sessionId)));
    }

    @Override
    public String toString() {
        return "dto.Qrcardsession[ sessionId=" + sessionId + " ]";
    }
}
