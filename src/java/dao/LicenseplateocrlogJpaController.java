package dao;

import dto.Licenseplateocrlog;
import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for {@link Licenseplateocrlog} — license plate OCR log persistence.
 * Replaces the raw-JDBC logic previously in OcrPersistenceService.
 */
public class LicenseplateocrlogJpaController {

    private final EntityManagerFactory emf;

    public LicenseplateocrlogJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Inserts a new OCR log entry and returns the generated ocr_id.
     *
     * @param ticketId        the associated ticket ID (null if not applicable)
     * @param bookingId       the associated booking ID (null if not applicable)
     * @param staffId         the ID of the staff member performing the OCR
     * @param eventType       the event type (CHECK_IN, CHECK_OUT, UNKNOWN)
     * @param expectedPlate   the expected license plate (null if unknown)
     * @param detectedPlate   the detected license plate (null if unreadable)
     * @param confidence      OCR confidence score (null if unavailable)
     * @param matchResult     the match comparison result (MATCH, MISMATCH, etc.)
     * @param ocrStatus       the OCR status (SUCCESS, OCR_ERROR, etc.)
     * @param imagePath       the relative path to the saved OCR image
     * @param provider        the OCR provider name
     * @param providerResponse the raw provider response (truncated to 4000 chars)
     * @param errorMessage    the error message (null if successful)
     * @return the generated ocr_id
     */
    public int create(Integer ticketId, Integer bookingId, int staffId, String eventType,
            String expectedPlate, String detectedPlate, BigDecimal confidence,
            String matchResult, String ocrStatus, String imagePath,
            String provider, String providerResponse, String errorMessage) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            Licenseplateocrlog log = new Licenseplateocrlog();
            log.setTicketId(ticketId != null && ticketId > 0 ? ticketId : null);
            log.setBookingId(bookingId != null && bookingId > 0 ? bookingId : null);
            log.setStaffId(staffId);
            log.setEventType(eventType);
            log.setExpectedPlate(nullIfBlank(expectedPlate));
            log.setDetectedPlate(nullIfBlank(detectedPlate));
            log.setConfidence(confidence);
            log.setMatchResult(matchResult);
            log.setOcrStatus(ocrStatus);
            log.setImagePath(imagePath);
            log.setProvider(provider);
            log.setProviderResponse(truncate(providerResponse, 4000));
            log.setErrorMessage(truncate(errorMessage, 500));
            log.setCreatedAt(new Date());

            em.persist(log);
            em.getTransaction().commit();
            return log.getOcrId();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    private String nullIfBlank(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) return value;
        return value.substring(0, max);
    }
}
