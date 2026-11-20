package dto;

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
 * JPA entity for fixed walk-in QR cards used at parking barriers.
 * Maps to the {@code dbo.QR_card} table.
 */
@Entity
@Table(name = "QR_card")
public class Qrcard implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "card_id")
    private Integer cardId;

    @Basic(optional = false)
    @Column(name = "card_code")
    private String cardCode;

    @Basic(optional = false)
    @Column(name = "qr_token")
    private String qrToken;

    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    @Column(name = "active_ticket_id")
    private Integer activeTicketId;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    public Qrcard() {
    }

    public Integer getCardId() { return cardId; }

    public String getCardCode() { return cardCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getActiveTicketId() { return activeTicketId; }
    public void setActiveTicketId(Integer activeTicketId) { this.activeTicketId = activeTicketId; }

    public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (cardId != null ? cardId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Qrcard)) return false;
        Qrcard other = (Qrcard) object;
        return (this.cardId != null || other.cardId == null)
                && (this.cardId == null || this.cardId.equals(other.cardId));
    }

    @Override
    public String toString() {
        return "dto.Qrcard[ cardId=" + cardId + " ]";
    }
}
