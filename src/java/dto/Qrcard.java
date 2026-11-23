package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * JPA entity for fixed walk-in QR cards used at parking barriers.
 * Maps to the {@code qr_card} table.
 */
@Entity
@Table(name = "qr_card")
@Getter
@Setter
@NoArgsConstructor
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
    private String status = "AVAILABLE";

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    @OneToMany(mappedBy = "card")
    private List<Qrcardsession> sessions;

    public Qrcard(Integer cardId) {
        this.cardId = cardId;
    }

    @Override
    public int hashCode() {
        return cardId != null ? cardId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Qrcard)) {
            return false;
        }
        Qrcard other = (Qrcard) object;
        return !((this.cardId == null && other.cardId != null)
                || (this.cardId != null && !this.cardId.equals(other.cardId)));
    }

    @Override
    public String toString() {
        return "dto.Qrcard[ cardId=" + cardId + " ]";
    }
}
