package dto;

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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * JPA entity representing the vehicle ownership change history.
 * Maps to the "Vehicle_ownership_history" table.
 */
@Entity
@Table(name = "Vehicle_ownership_history")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "VehicleOwnershipHistory.findAll", query = "SELECT v FROM VehicleOwnershipHistory v"),
    @NamedQuery(name = "VehicleOwnershipHistory.findByHistoryId", query = "SELECT v FROM VehicleOwnershipHistory v WHERE v.historyId = :historyId"),
    @NamedQuery(name = "VehicleOwnershipHistory.findByVehicleId", query = "SELECT v FROM VehicleOwnershipHistory v WHERE v.vehicle.vehicleId = :vehicleId"),
    @NamedQuery(name = "VehicleOwnershipHistory.findByChangedAt", query = "SELECT v FROM VehicleOwnershipHistory v WHERE v.changedAt = :changedAt")
})
public class VehicleOwnershipHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "history_id")
    private Integer historyId;

    @JoinColumn(name = "vehicle_id", referencedColumnName = "vehicle_id")
    @ManyToOne(optional = false)
    private Vehicle vehicle;

    @JoinColumn(name = "old_customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer oldCustomer;

    @JoinColumn(name = "new_customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer newCustomer;

    @Basic(optional = false)
    @Column(name = "changed_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date changedAt;

    @Column(name = "notes")
    private String notes;

    public VehicleOwnershipHistory() {
        this.changedAt = new Date();
    }

    public Integer getHistoryId() {
        return historyId;
    }

    public void setHistoryId(Integer historyId) {
        this.historyId = historyId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    public Customer getOldCustomer() {
        return oldCustomer;
    }

    public void setOldCustomer(Customer oldCustomer) {
        this.oldCustomer = oldCustomer;
    }

    public Customer getNewCustomer() {
        return newCustomer;
    }

    public void setNewCustomer(Customer newCustomer) {
        this.newCustomer = newCustomer;
    }

    public Date getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(Date changedAt) {
        this.changedAt = changedAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    @Override
    public int hashCode() {
        return historyId != null ? historyId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof VehicleOwnershipHistory)) {
            return false;
        }
        VehicleOwnershipHistory other = (VehicleOwnershipHistory) object;
        if ((this.historyId == null && other.historyId != null) || (this.historyId != null && !this.historyId.equals(other.historyId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.VehicleOwnershipHistory[ historyId=" + historyId + " ]";
    }
}
