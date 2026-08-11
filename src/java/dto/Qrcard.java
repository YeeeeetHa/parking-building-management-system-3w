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
 * JPA entity for fixed walk-in QR cards used at parking barriers.
 * Maps to the {@code dbo.QR_card} table.
 */
@Entity
@Table(name = "QR_card")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Qrcard.findAll", query = "SELECT q FROM Qrcard q"),
    @NamedQuery(name = "Qrcard.findByCardId", query = "SELECT q FROM Qrcard q WHERE q.cardId = :cardId"),
    @NamedQuery(name = "Qrcard.findByCardCode", query = "SELECT q FROM Qrcard q WHERE q.cardCode = :cardCode"),
    @NamedQuery(name = "Qrcard.findByStatus", query = "SELECT q FROM Qrcard q WHERE q.status = :status"),
    @NamedQuery(name = "Qrcard.findByActiveTicketId", query = "SELECT q FROM Qrcard q WHERE q.activeTicketId = :activeTicketId")
})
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

    public Qrcard(Integer cardId) {
        this.cardId = cardId;
    }

    public Integer getCardId() { return cardId; }
    public void setCardId(Integer cardId) { this.cardId = cardId; }

    public String getCardCode() { return cardCode; }
    public void setCardCode(String cardCode) { this.cardCode = cardCode; }

    public String getQrToken() { return qrToken; }
    public void setQrToken(String qrToken) { this.qrToken = qrToken; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getActiveTicketId() { return activeTicketId; }
    public void setActiveTicketId(Integer activeTicketId) { this.activeTicketId = activeTicketId; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    public Date getUpdatedAt() { return updatedAt; }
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
