package dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/** 
 * Represents a damage incident record within the system.
 * Manages manager-reviewed parking damage reports, associated costs, and resolutions.
 * Maps to the "Damage_incident" database table. 
 */
@Entity
@Table(name = "Damage_incident")
@XmlRootElement
public class Damageincident implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    /**
     * Unique identifier for the damage incident.
     * Maps to the "damage_incident_id" column.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "damage_incident_id")
    private Integer damageIncidentId;

    /**
     * Identifier of the associated booking.
     * Maps to the "booking_id" column. Optional — infrastructure/feedback
     * incidents have no booking.
     */
    @Column(name = "booking_id")
    private Integer bookingId;

    /**
     * Identifier of the associated parking ticket.
     * Maps to the "ticket_id" column.
     */
    @Column(name = "ticket_id")
    private Integer ticketId;

    /**
     * Identifier of the staff member who reported or handled the incident.
     * Maps to the "staff_id" column.
     */
    @Basic(optional = false)
    @Column(name = "staff_id")
    private Integer staffId;

    /**
     * Name of the customer involved in the incident.
     * Maps to the "customer_name" column.
     */
    @Column(name = "customer_name")
    private String customerName;

    /**
     * Contact phone number of the customer involved.
     * Maps to the "customer_phone" column.
     */
    @Column(name = "customer_phone")
    private String customerPhone;

    /**
     * License plate of the vehicle involved in the incident.
     * Maps to the "license_plate" column.
     */
    @Column(name = "license_plate")
    private String licensePlate;

    /**
     * Detailed description of the damage sustained.
     * Maps to the "incident_description" column.
     */
    @Basic(optional = false)
    @Column(name = "incident_description")
    private String incidentDescription;

    /**
     * Initial estimation of repair costs.
     * Maps to the "estimated_cost" column.
     */
    @Basic(optional = false)
    @Column(name = "estimated_cost")
    private BigDecimal estimatedCost;

    /**
     * Categorization of the damage severity.
     * Maps to the "damage_severity" column.
     */
    @Basic(optional = false)
    @Column(name = "damage_severity")
    private String damageSeverity;

    /**
     * URLs pointing to photographic evidence of the damage.
     * Maps to the "photo_urls" column.
     */
    @Column(name = "photo_urls")
    private String photoUrls;

    /**
     * Current state of the incident report.
     * Maps to the "status" column.
     */
    @Basic(optional = false)
    @Column(name = "status")
    private String status;

    /**
     * Classification of the damaged asset.
     * Maps to the "damage_type" column ('vehicle' or 'infrastructure').
     */
    @Basic(optional = false)
    @Column(name = "damage_type")
    private String damageType;

    /**
     * Origin of the incident record.
     * Maps to the "source_type" column ('manual', 'customer_issue', 'feedback').
     */
    @Column(name = "source_type")
    private String sourceType;

    /**
     * Identifier of the originating record (customer issue or feedback).
     * Maps to the "source_id" column.
     */
    @Column(name = "source_id")
    private Integer sourceId;

    /**
     * Identifier of the manager who reviewed the incident.
     * Maps to the "reviewed_by" column.
     */
    @Column(name = "reviewed_by")
    private Integer reviewedBy;

    /**
     * Additional notes provided during the review process.
     * Maps to the "review_note" column.
     */
    @Column(name = "review_note")
    private String reviewNote;

    /**
     * Final amount charged to the responsible party.
     * Maps to the "final_charge_amount" column.
     */
    @Column(name = "final_charge_amount")
    private BigDecimal finalChargeAmount;

    /**
     * Method used for collecting the final charge.
     * Maps to the "charge_method" column.
     */
    @Column(name = "charge_method")
    private String chargeMethod;

    /**
     * Timestamp indicating when the incident was logged.
     * Maps to the "created_at" column.
     */
    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    /**
     * Timestamp indicating the last modification to the incident record.
     * Maps to the "updated_at" column.
     */
    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    /**
     * Timestamp indicating when the incident was finalized or closed.
     * Maps to the "resolved_at" column.
     */
    @Column(name = "resolved_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date resolvedAt;

    /* ── Getters and Setters ────────────────────────── */

    /**
     * Retrieves the damage incident identifier.
     *
     * @return The incident ID.
     */
    public Integer getDamageIncidentId() { return damageIncidentId; }

    /**
     * Sets the damage incident identifier.
     *
     * @param damageIncidentId The new incident ID.
     */
    public void setDamageIncidentId(Integer damageIncidentId) { this.damageIncidentId = damageIncidentId; }

    /**
     * Retrieves the associated booking identifier.
     *
     * @return The booking ID.
     */
    public Integer getBookingId() { return bookingId; }

    /**
     * Sets the associated booking identifier.
     *
     * @param bookingId The new booking ID.
     */
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }

    /**
     * Retrieves the associated ticket identifier.
     *
     * @return The ticket ID.
     */
    public Integer getTicketId() { return ticketId; }

    /**
     * Sets the associated ticket identifier.
     *
     * @param ticketId The new ticket ID.
     */
    public void setTicketId(Integer ticketId) { this.ticketId = ticketId; }

    /**
     * Retrieves the identifier of the reporting staff member.
     *
     * @return The staff ID.
     */
    public Integer getStaffId() { return staffId; }

    /**
     * Sets the identifier of the reporting staff member.
     *
     * @param staffId The new staff ID.
     */
    public void setStaffId(Integer staffId) { this.staffId = staffId; }

    /**
     * Retrieves the involved customer's name.
     *
     * @return The customer name.
     */
    public String getCustomerName() { return customerName; }

    /**
     * Sets the involved customer's name.
     *
     * @param customerName The new customer name.
     */
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    /**
     * Retrieves the involved customer's phone number.
     *
     * @return The customer phone number.
     */
    public String getCustomerPhone() { return customerPhone; }

    /**
     * Sets the involved customer's phone number.
     *
     * @param customerPhone The new customer phone number.
     */
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }

    /**
     * Retrieves the involved vehicle's license plate.
     *
     * @return The license plate string.
     */
    public String getLicensePlate() { return licensePlate; }

    /**
     * Sets the involved vehicle's license plate.
     *
     * @param licensePlate The new license plate string.
     */
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }

    /**
     * Retrieves the description of the incident.
     *
     * @return The incident description.
     */
    public String getIncidentDescription() { return incidentDescription; }

    /**
     * Sets the description of the incident.
     *
     * @param incidentDescription The new incident description.
     */
    public void setIncidentDescription(String incidentDescription) { this.incidentDescription = incidentDescription; }

    /**
     * Retrieves the estimated cost of repairs.
     *
     * @return The estimated cost.
     */
    public BigDecimal getEstimatedCost() { return estimatedCost; }

    /**
     * Sets the estimated cost of repairs.
     *
     * @param estimatedCost The new estimated cost.
     */
    public void setEstimatedCost(BigDecimal estimatedCost) { this.estimatedCost = estimatedCost; }

    /**
     * Retrieves the assessed severity of the damage.
     *
     * @return The damage severity level.
     */
    public String getDamageSeverity() { return damageSeverity; }

    /**
     * Sets the assessed severity of the damage.
     *
     * @param damageSeverity The new damage severity level.
     */
    public void setDamageSeverity(String damageSeverity) { this.damageSeverity = damageSeverity; }

    /**
     * Retrieves the URLs for incident photographs.
     *
     * @return The photo URLs string.
     */
    public String getPhotoUrls() { return photoUrls; }

    /**
     * Sets the URLs for incident photographs.
     *
     * @param photoUrls The new photo URLs string.
     */
    public void setPhotoUrls(String photoUrls) { this.photoUrls = photoUrls; }

    /**
     * Retrieves the current processing status.
     *
     * @return The incident status.
     */
    public String getStatus() { return status; }

    /**
     * Sets the current processing status.
     *
     * @param status The new incident status.
     */
    public void setStatus(String status) { this.status = status; }

    /**
     * Retrieves the damaged asset classification.
     *
     * @return The damage type string.
     */
    public String getDamageType() { return damageType; }

    /**
     * Sets the damaged asset classification.
     *
     * @param damageType The new damage type string.
     */
    public void setDamageType(String damageType) { this.damageType = damageType; }

    /**
     * Retrieves the origin of the incident record.
     *
     * @return The source type string.
     */
    public String getSourceType() { return sourceType; }

    /**
     * Sets the origin of the incident record.
     *
     * @param sourceType The new source type string.
     */
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    /**
     * Retrieves the identifier of the originating record.
     *
     * @return The source ID.
     */
    public Integer getSourceId() { return sourceId; }

    /**
     * Sets the identifier of the originating record.
     *
     * @param sourceId The new source ID.
     */
    public void setSourceId(Integer sourceId) { this.sourceId = sourceId; }

    /**
     * Retrieves the identifier of the reviewing manager.
     *
     * @return The reviewer ID.
     */
    public Integer getReviewedBy() { return reviewedBy; }

    /**
     * Sets the identifier of the reviewing manager.
     *
     * @param reviewedBy The new reviewer ID.
     */
    public void setReviewedBy(Integer reviewedBy) { this.reviewedBy = reviewedBy; }

    /**
     * Retrieves the notes appended during the review.
     *
     * @return The review note string.
     */
    public String getReviewNote() { return reviewNote; }

    /**
     * Sets the notes appended during the review.
     *
     * @param reviewNote The new review note string.
     */
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }

    /**
     * Retrieves the final settled charge amount.
     *
     * @return The final charge amount.
     */
    public BigDecimal getFinalChargeAmount() { return finalChargeAmount; }

    /**
     * Sets the final settled charge amount.
     *
     * @param finalChargeAmount The new final charge amount.
     */
    public void setFinalChargeAmount(BigDecimal finalChargeAmount) { this.finalChargeAmount = finalChargeAmount; }

    /**
     * Retrieves the mechanism used for charge collection.
     *
     * @return The charge method string.
     */
    public String getChargeMethod() { return chargeMethod; }

    /**
     * Sets the mechanism used for charge collection.
     *
     * @param chargeMethod The new charge method string.
     */
    public void setChargeMethod(String chargeMethod) { this.chargeMethod = chargeMethod; }

    /**
     * Retrieves the record creation timestamp.
     *
     * @return The creation date.
     */
    public Date getCreatedAt() { return createdAt; }

    /**
     * Sets the record creation timestamp.
     *
     * @param createdAt The new creation date.
     */
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    /**
     * Retrieves the last modification timestamp.
     *
     * @return The update date.
     */
    public Date getUpdatedAt() { return updatedAt; }

    /**
     * Sets the last modification timestamp.
     *
     * @param updatedAt The new update date.
     */
    public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

    /**
     * Retrieves the resolution timestamp.
     *
     * @return The resolution date.
     */
    public Date getResolvedAt() { return resolvedAt; }

    /**
     * Sets the resolution timestamp.
     *
     * @param resolvedAt The new resolution date.
     */
    public void setResolvedAt(Date resolvedAt) { this.resolvedAt = resolvedAt; }
}
