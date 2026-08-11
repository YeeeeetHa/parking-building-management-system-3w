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
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 * Represents a customer entity within the system.
 * Stores personal details, security credentials, lockout tracking, and manages linked vehicles, bookings, and monthly passes.
 * Maps to the "Customer" database table.
 */
@Entity
@Table(name = "Customer")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Customer.findAll", query = "SELECT c FROM Customer c"),
    @NamedQuery(name = "Customer.findByCustomerId", query = "SELECT c FROM Customer c WHERE c.customerId = :customerId"),
    @NamedQuery(name = "Customer.findByName", query = "SELECT c FROM Customer c WHERE c.name = :name"),
    @NamedQuery(name = "Customer.findByPhone", query = "SELECT c FROM Customer c WHERE c.phone = :phone"),
    @NamedQuery(name = "Customer.findByEmail", query = "SELECT c FROM Customer c WHERE c.email = :email"),
    @NamedQuery(name = "Customer.findByIdentityCard", query = "SELECT c FROM Customer c WHERE c.identityCard = :identityCard"),
    @NamedQuery(name = "Customer.findByStatus", query = "SELECT c FROM Customer c WHERE c.status = :status"),
    @NamedQuery(name = "Customer.findByCreatedAt", query = "SELECT c FROM Customer c WHERE c.createdAt = :createdAt")})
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
     * Primary phone number for contacting the customer.
     * Maps to the "phone" column.
     */
    @Basic(optional = false)
    @Column(name = "phone")
    private String phone;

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

    /**
     * Constructor for creating a Customer instance with a specific ID.
     *
     * @param customerId Unique identifier of the customer.
     */
    public Customer(Integer customerId) {
        this.customerId = customerId;
    }

    /**
     * Constructor for initializing mandatory fields of the Customer.
     *
     * @param customerId Unique identifier of the customer.
     * @param name Full name of the customer.
     * @param phone Primary phone number.
     * @param email Email address.
     * @param passwordHash Hashed password.
     * @param createdAt Registration timestamp.
     */
    public Customer(Integer customerId, String name, String phone, String email, String passwordHash, Date createdAt) {
        this.customerId = customerId;
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    /* ── Getters and Setters ────────────────────────── */

    public Integer getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Integer customerId) {
        this.customerId = customerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    @XmlTransient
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

    @XmlTransient
    public List<Vehicle> getVehicleList() {
        return vehicleList;
    }

    public void setVehicleList(List<Vehicle> vehicleList) {
        this.vehicleList = vehicleList;
    }

    @XmlTransient
    public List<MonthlyPass> getMonthlyPassList() {
        return monthlyPassList;
    }

    public void setMonthlyPassList(List<MonthlyPass> monthlyPassList) {
        this.monthlyPassList = monthlyPassList;
    }

    @XmlTransient
    public List<Booking> getBookingList() {
        return bookingList;
    }

    public void setBookingList(List<Booking> bookingList) {
        this.bookingList = bookingList;
    }

    @XmlTransient
    public List<Feedback> getFeedbackList() {
        return feedbackList;
    }

    public void setFeedbackList(List<Feedback> feedbackList) {
        this.feedbackList = feedbackList;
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
