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
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a customer's monthly parking pass subscription.
 * Maps to the "Monthly_pass" database table.
 */
@Entity
@Table(name = "Monthly_pass")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "MonthlyPass.findAll", query = "SELECT m FROM MonthlyPass m"),
    @NamedQuery(name = "MonthlyPass.findByPassId", query = "SELECT m FROM MonthlyPass m WHERE m.passId = :passId"),
    @NamedQuery(name = "MonthlyPass.findByPassCode", query = "SELECT m FROM MonthlyPass m WHERE m.passCode = :passCode"),
    @NamedQuery(name = "MonthlyPass.findByLicensePlate", query = "SELECT m FROM MonthlyPass m WHERE m.licensePlate = :licensePlate"),
    @NamedQuery(name = "MonthlyPass.findByStatus", query = "SELECT m FROM MonthlyPass m WHERE m.status = :status")})
public class MonthlyPass implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "pass_id")
    private Integer passId;

    @Basic(optional = false)
    @Column(name = "pass_code")
    private String passCode;

    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = false)
    private Customer customer;

    @JoinColumn(name = "plan_id", referencedColumnName = "plan_id")
    @ManyToOne(optional = false)
    private MonthlyPassPlan plan;

    @Basic(optional = false)
    @Column(name = "license_plate")
    private String licensePlate;

    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id")
    @ManyToOne(optional = false)
    private Vehicletype vehicleType;

    @Basic(optional = false)
    @Column(name = "start_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Date startDate;

    @Basic(optional = false)
    @Column(name = "end_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Date endDate;

    @Basic(optional = false)
    @Column(name = "price_paid")
    private BigDecimal pricePaid;

    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    @Column(name = "deactivation_reason")
    private String deactivationReason;

    @JoinColumn(name = "deactivated_by_staff_id", referencedColumnName = "staff_id")
    @ManyToOne
    private Staff deactivatedByStaff;

    @JoinColumn(name = "payment_method_id", referencedColumnName = "payment_method_id")
    @ManyToOne
    private Paymentmethod paymentMethod;

    @Column(name = "vnpay_txn_ref")
    private String vnpayTxnRef;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Column(name = "last_renewal_price")
    private BigDecimal lastRenewalPrice;

    @Basic(optional = false)
    @Column(name = "total_paid")
    private BigDecimal totalPaid;

    @Basic(optional = false)
    @Column(name = "renewal_count")
    private int renewalCount;

    @Column(name = "last_renewed_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lastRenewedAt;

    @OneToMany(mappedBy = "monthlyPass")
    private List<Ticket> ticketList;

    public MonthlyPass() {
    }

    public MonthlyPass(Integer passId) {
        this.passId = passId;
    }

    public Integer getPassId() {
        return passId;
    }

    public void setPassId(Integer passId) {
        this.passId = passId;
    }

    public String getPassCode() {
        return passCode;
    }

    public void setPassCode(String passCode) {
        this.passCode = passCode;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public MonthlyPassPlan getPlan() {
        return plan;
    }

    public void setPlan(MonthlyPassPlan plan) {
        this.plan = plan;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public void setLicensePlate(String licensePlate) {
        this.licensePlate = licensePlate;
    }

    public Vehicletype getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(Vehicletype vehicleType) {
        this.vehicleType = vehicleType;
    }

    public Date getStartDate() {
        return startDate;
    }

    public void setStartDate(Date startDate) {
        this.startDate = startDate;
    }

    public Date getEndDate() {
        return endDate;
    }

    public void setEndDate(Date endDate) {
        this.endDate = endDate;
    }

    public BigDecimal getPricePaid() {
        return pricePaid;
    }

    public void setPricePaid(BigDecimal pricePaid) {
        this.pricePaid = pricePaid;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDeactivationReason() {
        return deactivationReason;
    }

    public void setDeactivationReason(String deactivationReason) {
        this.deactivationReason = deactivationReason;
    }

    public Staff getDeactivatedByStaff() {
        return deactivatedByStaff;
    }

    public void setDeactivatedByStaff(Staff deactivatedByStaff) {
        this.deactivatedByStaff = deactivatedByStaff;
    }

    public Paymentmethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(Paymentmethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getVnpayTxnRef() {
        return vnpayTxnRef;
    }

    public void setVnpayTxnRef(String vnpayTxnRef) {
        this.vnpayTxnRef = vnpayTxnRef;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public BigDecimal getLastRenewalPrice() { return lastRenewalPrice; }
    public void setLastRenewalPrice(BigDecimal value) { this.lastRenewalPrice = value; }
    public BigDecimal getTotalPaid() { return totalPaid; }
    public void setTotalPaid(BigDecimal value) { this.totalPaid = value; }
    public int getRenewalCount() { return renewalCount; }
    public void setRenewalCount(int value) { this.renewalCount = value; }
    public Date getLastRenewedAt() { return lastRenewedAt; }
    public void setLastRenewedAt(Date value) { this.lastRenewedAt = value; }

    @XmlTransient
    public List<Ticket> getTicketList() {
        return ticketList;
    }

    public void setTicketList(List<Ticket> ticketList) {
        this.ticketList = ticketList;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (passId != null ? passId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof MonthlyPass)) {
            return false;
        }
        MonthlyPass other = (MonthlyPass) object;
        return !((this.passId == null && other.passId != null) || (this.passId != null && !this.passId.equals(other.passId)));
    }

    @Override
    public String toString() {
        return "dto.MonthlyPass[ passId=" + passId + " ]";
    }
}
