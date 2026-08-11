/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Slot_hold")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Slothold.findAll", query = "SELECT s FROM Slothold s"),
    @NamedQuery(name = "Slothold.findBySlotHoldId", query = "SELECT s FROM Slothold s WHERE s.slotHoldId = :slotHoldId"),
    @NamedQuery(name = "Slothold.findBySlotId", query = "SELECT s FROM Slothold s WHERE s.slotId = :slotId"),
    @NamedQuery(name = "Slothold.findByHoldToken", query = "SELECT s FROM Slothold s WHERE s.holdToken = :holdToken"),
    @NamedQuery(name = "Slothold.findByArrivalTime", query = "SELECT s FROM Slothold s WHERE s.arrivalTime = :arrivalTime"),
    @NamedQuery(name = "Slothold.findByDepartureTime", query = "SELECT s FROM Slothold s WHERE s.departureTime = :departureTime"),
    @NamedQuery(name = "Slothold.findByHoldUntil", query = "SELECT s FROM Slothold s WHERE s.holdUntil = :holdUntil"),
    @NamedQuery(name = "Slothold.findByStatus", query = "SELECT s FROM Slothold s WHERE s.status = :status"),
    @NamedQuery(name = "Slothold.findByCreatedAt", query = "SELECT s FROM Slothold s WHERE s.createdAt = :createdAt"),
    @NamedQuery(name = "Slothold.findByReleaseReason", query = "SELECT s FROM Slothold s WHERE s.releaseReason = :releaseReason")})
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

    public Slothold() {
    }

    public Slothold(Integer slotHoldId) {
        this.slotHoldId = slotHoldId;
    }

    public Slothold(Integer slotHoldId, int slotId, String holdToken, Date arrivalTime, Date departureTime, Date holdUntil, String status, Date createdAt) {
        this.slotHoldId = slotHoldId;
        this.slotId = slotId;
        this.holdToken = holdToken;
        this.arrivalTime = arrivalTime;
        this.departureTime = departureTime;
        this.holdUntil = holdUntil;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Integer getSlotHoldId() {
        return slotHoldId;
    }

    public void setSlotHoldId(Integer slotHoldId) {
        this.slotHoldId = slotHoldId;
    }

    public int getSlotId() {
        return slotId;
    }

    public void setSlotId(int slotId) {
        this.slotId = slotId;
    }

    public String getHoldToken() {
        return holdToken;
    }

    public void setHoldToken(String holdToken) {
        this.holdToken = holdToken;
    }

    public Date getArrivalTime() {
        return arrivalTime;
    }

    public void setArrivalTime(Date arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    public Date getDepartureTime() {
        return departureTime;
    }

    public void setDepartureTime(Date departureTime) {
        this.departureTime = departureTime;
    }

    public Date getHoldUntil() {
        return holdUntil;
    }

    public void setHoldUntil(Date holdUntil) {
        this.holdUntil = holdUntil;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public String getReleaseReason() {
        return releaseReason;
    }

    public void setReleaseReason(String releaseReason) {
        this.releaseReason = releaseReason;
    }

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
