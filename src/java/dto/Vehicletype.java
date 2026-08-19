/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 *
 * @author Walter Otter
 */
@Entity
@Table(name = "Vehicle_type")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Vehicletype.findAll", query = "SELECT v FROM Vehicletype v"),
    @NamedQuery(name = "Vehicletype.findByVehicleTypeId", query = "SELECT v FROM Vehicletype v WHERE v.vehicleTypeId = :vehicleTypeId"),
    @NamedQuery(name = "Vehicletype.findByTypeName", query = "SELECT v FROM Vehicletype v WHERE v.typeName = :typeName"),
    @NamedQuery(name = "Vehicletype.findByPricePerHour", query = "SELECT v FROM Vehicletype v WHERE v.pricePerHour = :pricePerHour"),
    @NamedQuery(name = "Vehicletype.findByPricePerDay", query = "SELECT v FROM Vehicletype v WHERE v.pricePerDay = :pricePerDay"),
    @NamedQuery(name = "Vehicletype.findByDescription", query = "SELECT v FROM Vehicletype v WHERE v.description = :description")})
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
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Column(name = "price_per_hour")
    private BigDecimal pricePerHour;
    @Column(name = "price_per_day")
    private BigDecimal pricePerDay;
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

    public Vehicletype(Integer vehicleTypeId, String typeName, BigDecimal pricePerHour, BigDecimal pricePerDay) {
        this.vehicleTypeId = vehicleTypeId;
        this.typeName = typeName;
        this.pricePerHour = pricePerHour;
        this.pricePerDay = pricePerDay;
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

    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }

    public void setPricePerHour(BigDecimal pricePerHour) {
        this.pricePerHour = pricePerHour;
    }

    public BigDecimal getPricePerDay() {
        return pricePerDay;
    }

    public void setPricePerDay(BigDecimal pricePerDay) {
        this.pricePerDay = pricePerDay;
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

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    @XmlTransient
    public List<Booking> getBookingList() {
        return bookingList;
    }

    public void setBookingList(List<Booking> bookingList) {
        this.bookingList = bookingList;
    }

    @XmlTransient
    public List<Pricingrules> getPricingrulesList() {
        return pricingrulesList;
    }

    public void setPricingrulesList(List<Pricingrules> pricingrulesList) {
        this.pricingrulesList = pricingrulesList;
    }

    @XmlTransient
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
