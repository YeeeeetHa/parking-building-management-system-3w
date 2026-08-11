package service;

import dao.LicenseplateocrlogJpaController;
import utils.JpaFactory;
import java.math.BigDecimal;

import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;

/**
 * OcrPersistenceService — JPA-based persistence for license plate OCR logs
 * and ticket context lookups.
 *
 * <p>Migrated from raw JDBC (DbUtils).</p>
 */
public class OcrPersistenceService {

    private final LicenseplateocrlogJpaController dao = new LicenseplateocrlogJpaController(
            JpaFactory.getEntityManagerFactory());

    /* ── Result types ──────────────────────────────────────────────────────── */

    public static class TicketContext {
        public final int bookingId;
        public final String expectedPlate;

        public TicketContext(int bookingId, String expectedPlate) {
            this.bookingId = bookingId;
            this.expectedPlate = expectedPlate;
        }
    }

    /* ── Database operations ───────────────────────────────────────────────── */

    public TicketContext loadTicketContext(int ticketId) {
        EntityManagerFactory emf = JpaFactory.getEntityManagerFactory();
        EntityManager em = emf.createEntityManager();
        try {
            Object[] row = (Object[]) em.createNativeQuery(
                    "SELECT t.booking_id, "
                            + "COALESCE(NULLIF(t.license_plate_snapshot, ''), b.license_plate) "
                            + "FROM dbo.Ticket t LEFT JOIN dbo.Booking b ON b.booking_id = t.booking_id "
                            + "WHERE t.ticket_id = ?")
                    .setParameter(1, ticketId)
                    .getSingleResult();
            int bookingId = row[0] != null ? ((Number) row[0]).intValue() : 0;
            String expectedPlate = row[1] != null ? row[1].toString() : null;
            return new TicketContext(bookingId, expectedPlate);
        } catch (javax.persistence.NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    public int insertOcrLog(int staffId, int ticketId, Integer bookingId, String action,
            String expectedPlate, LicensePlateOcrService.OcrResult ocr, String matchResult,
            String imagePath) {
        return dao.create(
                ticketId > 0 ? ticketId : null,
                bookingId,
                staffId,
                action,
                expectedPlate,
                ocr.getPlate(),
                ocr.getConfidence() != null
                        ? BigDecimal.valueOf(ocr.getConfidence()) : null,
                matchResult,
                ocr.getStatus(),
                imagePath,
                "PLATE_RECOGNIZER",
                ocr.getRawResponse(),
                ocr.getErrorMessage());
    }
}
