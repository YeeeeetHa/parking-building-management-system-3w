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
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Slot_hold")
@Getter
@Setter
@NoArgsConstructor
public class Slothold implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Column(name = "slot_hold_id")
    private Integer slotHoldId;
    @Basic(optional = false)
    @Column(name = "slot_id")
    private int slotId;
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
    private String status;
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    @Column(name = "release_reason")
    private String releaseReason;

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (slotHoldId != null ? slotHoldId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Slothold)) {
            return false;
        }
        Slothold other = (Slothold) object;
        if ((this.slotHoldId == null && other.slotHoldId != null) || (this.slotHoldId != null && !this.slotHoldId.equals(other.slotHoldId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Slothold[ slotHoldId=" + slotHoldId + " ]";
    }
    
}
