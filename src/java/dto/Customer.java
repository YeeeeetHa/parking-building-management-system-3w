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
 * Represents a customer entity within the system.
 * Stores personal details, security credentials, lockout tracking, and manages linked vehicles, bookings, and monthly passes.
 * Maps to the "Customer" database table.
 */
@Entity
@Table(name = "Customer")
public class Customer implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the customer.
     * Maps to the "customer_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "customer_id")
    private Integer customerId;

    /**
     * Full name of the customer.
     * Maps to the "name" column.
     */
    @Basic(optional = false)
    @Column(name = "name")
    private String name;

    /**
     * Email address for electronic communication and login.
     * Maps to the "email" column.
     */
    @Basic(optional = false)
    @Column(name = "email")
    private String email;

    /**
     * Hashed password for authentication.
     * Maps to the "password_hash" column.
     */
    @Basic(optional = false)
    @Column(name = "password_hash")
    private String passwordHash;

    /**
     * National ID card or Citizen Identity Card number.
     * Maps to the "identity_card" column.
     */
    @Column(name = "identity_card")
    private String identityCard;

    /**
     * Physical address for location reference.
     * Maps to the "address" column.
     */
    @Column(name = "address")
    private String address;

    /**
     * Account operational status (ACTIVE, LOCKED, SUSPENDED).
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status = "ACTIVE";

    /**
     * Consecutive failed login attempt count for brute-force tracking.
     * Maps to the "failed_attempts" column.
     */
    @Basic(optional = false)
    @Column(name = "failed_attempts")
    private Integer failedAttempts = 0;

    /**
     * Timestamp indicating expiration of temporary brute-force lockout.
     * Maps to the "locked_until" column.
     */
    @Column(name = "locked_until")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lockedUntil;

    /**
     * Timestamp recording when the customer profile was established.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Collection of vehicles registered to the customer.
     * Mapped by the "customerId" field in the Vehicle entity.
     */
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "customerId")
    private List<Vehicle> vehicleList;

    /**
     * Collection of monthly passes held by the customer.
     * Mapped by the "customer" field in the MonthlyPass entity.
     */
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "customer")
    private List<MonthlyPass> monthlyPassList;

    /**
     * Collection of bookings associated with the customer.
     * Mapped by the "customer" field in the Booking entity.
     */
    @OneToMany(mappedBy = "customer")
    private List<Booking> bookingList;

    /**
     * Collection of feedback submissions associated with the customer.
     * Mapped by the "customer" field in the Feedback entity.
     */
    @OneToMany(mappedBy = "customer")
    private List<Feedback> feedbackList;

    /* ── Constructors ───────────────────────────────── */

    /**
     * Default constructor for creating an empty Customer instance.
     */
    public Customer() {
    }

    /* ── Getters and Setters ────────────────────────── */

    public Integer getCustomerId() {
        return customerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getIdentityCard() {
        return identityCard;
    }

    public void setIdentityCard(String identityCard) {
        this.identityCard = identityCard;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getFailedAttempts() {
        return failedAttempts;
    }

    public void setFailedAttempts(Integer failedAttempts) {
        this.failedAttempts = failedAttempts;
    }

    public Date getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Date lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public List<Vehicle> getVehicleList() {
        return vehicleList;
    }

    public void setVehicleList(List<Vehicle> vehicleList) {
        this.vehicleList = vehicleList;
    }

    public List<MonthlyPass> getMonthlyPassList() {
        return monthlyPassList;
    }

    public List<Booking> getBookingList() {
        return bookingList;
    }

    /* ── Overrides ──────────────────────────────────── */

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (customerId != null ? customerId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Customer)) {
            return false;
        }
        Customer other = (Customer) object;
        if ((this.customerId == null && other.customerId != null) || (this.customerId != null && !this.customerId.equals(other.customerId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.Customer[ customerId=" + customerId + " ]";
    }
}
