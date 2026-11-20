/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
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
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Vehicle_type")
public class Vehicletype implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "vehicle_type_id")
    private Integer vehicleTypeId;
    @Basic(optional = false)
    @Column(name = "type_name")
    private String typeName;
    @Column(name = "description")
    private String description;
    @Column(name = "is_active")
    private Boolean isActive = true;
    @Column(name = "created_at", insertable = false, updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "vehicleTypeId")
    private List<Booking> bookingList;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "vehicleTypeId")
    private List<Pricingrules> pricingrulesList;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "vehicleTypeId")
    private List<Vehicle> vehicleList;

    public Vehicletype() {
    }

    public Vehicletype(Integer vehicleTypeId) {
        this.vehicleTypeId = vehicleTypeId;
    }

    public Integer getVehicleTypeId() {
        return vehicleTypeId;
    }

    public void setVehicleTypeId(Integer vehicleTypeId) {
        this.vehicleTypeId = vehicleTypeId;
    }

    public String getTypeName() {
        return typeName;
    }

    public void setTypeName(String typeName) {
        this.typeName = typeName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getIsActive() {
        return isActive == null ? Boolean.TRUE : isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public List<Booking> getBookingList() {
        return bookingList;
    }

    public void setBookingList(List<Booking> bookingList) {
        this.bookingList = bookingList;
    }

    public List<Pricingrules> getPricingrulesList() {
        return pricingrulesList;
    }

    public void setPricingrulesList(List<Pricingrules> pricingrulesList) {
        this.pricingrulesList = pricingrulesList;
    }

    public List<Vehicle> getVehicleList() {
        return vehicleList;
    }

    public void setVehicleList(List<Vehicle> vehicleList) {
        this.vehicleList = vehicleList;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (vehicleTypeId != null ? vehicleTypeId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Vehicletype)) {
            return false;
        }
        Vehicletype other = (Vehicletype) object;
        if ((this.vehicleTypeId == null && other.vehicleTypeId != null) || (this.vehicleTypeId != null && !this.vehicleTypeId.equals(other.vehicleTypeId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Vehicletype[ vehicleTypeId=" + vehicleTypeId + " ]";
    }
    
}
