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
import javax.persistence.Transient;

/**
 * Temporary slot reservation hold.
 * Maps to the {@code slot_hold} table.
 */
@Entity
@Table(name = "slot_hold")
@Getter
@Setter
@NoArgsConstructor
public class Slothold implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "slot_hold_id")
    private Integer slotHoldId;

    @JoinColumn(name = "slot_id", referencedColumnName = "slot_id")
    @ManyToOne(optional = false)
    private Parkingslot slot;

    @Basic(optional = false)
    @Column(name = "hold_token")
    private String holdToken;

    @Basic(optional = false)
    @Column(name = "arrival_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date arrivalTime;

    @Basic(optional = false)
    @Column(name = "departure_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date departureTime;

    @Basic(optional = false)
    @Column(name = "hold_until")
    @Temporal(TemporalType.TIMESTAMP)
    private Date holdUntil;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Column(name = "release_reason")
    private String releaseReason;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Transient
    public int getSlotId() {
        return slot != null && slot.getSlotId() != null ? slot.getSlotId() : 0;
    }

    @Transient
    public void setSlotId(int slotId) {
        this.slot = new Parkingslot(slotId);
    }

    @Override
    public int hashCode() {
        return slotHoldId != null ? slotHoldId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Slothold)) {
            return false;
        }
        Slothold other = (Slothold) object;
        return !((this.slotHoldId == null && other.slotHoldId != null)
                || (this.slotHoldId != null && !this.slotHoldId.equals(other.slotHoldId)));
    }

    @Override
    public String toString() {
        return "dto.Slothold[ slotHoldId=" + slotHoldId + " ]";
    }
}
