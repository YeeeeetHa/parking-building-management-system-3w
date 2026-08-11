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
import javax.persistence.Lob;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

/**
 * JPA entity for license plate OCR recognition logs.
 * Maps to the {@code dbo.License_plate_ocr_log} table.
 */
@Entity
@Table(name = "License_plate_ocr_log")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Licenseplateocrlog.findAll", query = "SELECT l FROM Licenseplateocrlog l"),
    @NamedQuery(name = "Licenseplateocrlog.findByOcrId", query = "SELECT l FROM Licenseplateocrlog l WHERE l.ocrId = :ocrId"),
    @NamedQuery(name = "Licenseplateocrlog.findByTicketId", query = "SELECT l FROM Licenseplateocrlog l WHERE l.ticketId = :ticketId"),
    @NamedQuery(name = "Licenseplateocrlog.findByEventType", query = "SELECT l FROM Licenseplateocrlog l WHERE l.eventType = :eventType")
})
public class Licenseplateocrlog implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "ocr_id")
    private Integer ocrId;

    @Column(name = "ticket_id")
    private Integer ticketId;

    @Column(name = "booking_id")
    private Integer bookingId;

    @Basic(optional = false)
    @Column(name = "staff_id")
    private int staffId;

    @Basic(optional = false)
    @Column(name = "event_type")
    private String eventType;

    @Column(name = "expected_plate")
    private String expectedPlate;

    @Column(name = "detected_plate")
    private String detectedPlate;

    @Column(name = "confidence")
    private BigDecimal confidence;

    @Basic(optional = false)
    @Column(name = "match_result")
    private String matchResult;

    @Basic(optional = false)
    @Column(name = "ocr_status")
    private String ocrStatus;

    @Basic(optional = false)
    @Column(name = "image_path")
    private String imagePath;

    @Basic(optional = false)
    @Column(name = "provider")
    private String provider;

    @Lob
    @Column(name = "provider_response")
    private String providerResponse;

    @Column(name = "error_message")
    private String errorMessage;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    public Licenseplateocrlog() {
    }

    public Licenseplateocrlog(Integer ocrId) {
        this.ocrId = ocrId;
    }

    public Integer getOcrId() { return ocrId; }
    public void setOcrId(Integer ocrId) { this.ocrId = ocrId; }

    public Integer getTicketId() { return ticketId; }
    public void setTicketId(Integer ticketId) { this.ticketId = ticketId; }

    public Integer getBookingId() { return bookingId; }
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }

    public int getStaffId() { return staffId; }
    public void setStaffId(int staffId) { this.staffId = staffId; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getExpectedPlate() { return expectedPlate; }
    public void setExpectedPlate(String expectedPlate) { this.expectedPlate = expectedPlate; }

    public String getDetectedPlate() { return detectedPlate; }
    public void setDetectedPlate(String detectedPlate) { this.detectedPlate = detectedPlate; }

    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }

    public String getMatchResult() { return matchResult; }
    public void setMatchResult(String matchResult) { this.matchResult = matchResult; }

    public String getOcrStatus() { return ocrStatus; }
    public void setOcrStatus(String ocrStatus) { this.ocrStatus = ocrStatus; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getProviderResponse() { return providerResponse; }
    public void setProviderResponse(String providerResponse) { this.providerResponse = providerResponse; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (ocrId != null ? ocrId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Licenseplateocrlog)) return false;
        Licenseplateocrlog other = (Licenseplateocrlog) object;
        return (this.ocrId != null || other.ocrId == null)
                && (this.ocrId == null || this.ocrId.equals(other.ocrId));
    }

    @Override
    public String toString() {
        return "dto.Licenseplateocrlog[ ocrId=" + ocrId + " ]";
    }
}
