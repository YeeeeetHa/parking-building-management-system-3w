package test;

import service.OcrPersistenceService;
import service.OcrPersistenceService.TicketContext;
import service.LicensePlateOcrService;
import service.LicensePlateOcrService.OcrResult;

/**
 * Pre-migration test for OcrPersistenceService (raw JDBC via DbUtils).
 * Validates loadTicketContext() and insertOcrLog() before JPA migration.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433
 * with seeded Ticket and Booking tables.</p>
 */
public class OcrPersistenceServiceTest {

    public static void main(String[] args) throws Exception {
        System.out.println("=== OcrPersistenceService Pre-Migration Test ===\n");

        OcrPersistenceService service = new OcrPersistenceService();

        // ── Test 1: loadTicketContext() — non-existent ticket ─────────────
        System.out.println("Test 1: loadTicketContext() — non-existent ticket");
        System.out.println("  Input:  ticketId=99999");
        TicketContext ctx = service.loadTicketContext(99999);
        System.out.println("  Return: " + (ctx == null ? "null" : "TicketContext{bookingId=" + ctx.bookingId + "}"));
        if (ctx != null) {
            System.out.println("  FAIL — expected null for non-existent ticket");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 2: loadTicketContext() — existing ticket ─────────────────
        System.out.println("Test 2: loadTicketContext() — existing ticket");
        Integer existingTicketId = findExistingTicketId();
        if (existingTicketId == null) {
            System.out.println("  SKIP — no tickets found in database\n");
        } else {
            System.out.println("  Input:  ticketId=" + existingTicketId);
            TicketContext realCtx = service.loadTicketContext(existingTicketId);
            if (realCtx == null) {
                System.out.println("  FAIL — expected non-null context for existing ticket");
                System.exit(1);
            }
            System.out.println("  Return: TicketContext{bookingId=" + realCtx.bookingId 
                    + ", expectedPlate='" + realCtx.expectedPlate + "'}");
            System.out.println("  PASS\n");

            // ── Test 3: insertOcrLog() — valid insert ─────────────────────
            System.out.println("Test 3: insertOcrLog() — valid insert");
            LicensePlateOcrService.OcrResult mockOcr = LicensePlateOcrService.OcrResult.success(
                    "51A-12345", 0.95, "{\"results\":[{\"plate\":\"51A-12345\"}]}");
            System.out.println("  Input:  staffId=1, ticketId=" + existingTicketId 
                    + ", bookingId=" + realCtx.bookingId
                    + ", action='CHECK_IN', expectedPlate='" + realCtx.expectedPlate + "'"
                    + ", detectedPlate='" + mockOcr.getPlate() + "', confidence=" + mockOcr.getConfidence()
                    + ", matchResult='MATCH', imagePath='/ocr/test.jpg'");

            int ocrId = service.insertOcrLog(1, existingTicketId, 
                    realCtx.bookingId > 0 ? realCtx.bookingId : null,
                    "CHECK_IN", realCtx.expectedPlate, mockOcr, "MATCH", "/ocr/test.jpg");

            System.out.println("  Return: ocr_id=" + ocrId);
            if (ocrId <= 0) {
                System.out.println("  FAIL — expected positive ocr_id");
                System.exit(1);
            }
            System.out.println("  PASS\n");

            // ── Test 4: insertOcrLog() — null booking ─────────────────────
            System.out.println("Test 4: insertOcrLog() — null booking");
            LicensePlateOcrService.OcrResult mismatchOcr = LicensePlateOcrService.OcrResult.success(
                    "52B-67890", 0.88, "{\"results\":[{\"plate\":\"52B-67890\"}]}");
            System.out.println("  Input:  staffId=2, ticketId=" + existingTicketId 
                    + ", bookingId=null, action='CHECK_OUT'"
                    + ", detectedPlate='" + mismatchOcr.getPlate() + "', matchResult='MISMATCH'");

            int ocrId2 = service.insertOcrLog(2, existingTicketId, null,
                    "CHECK_OUT", null, mismatchOcr, "MISMATCH", "/ocr/test2.jpg");

            System.out.println("  Return: ocr_id=" + ocrId2);
            if (ocrId2 <= 0) {
                System.out.println("  FAIL — expected positive ocr_id for null booking");
                System.exit(1);
            }
            System.out.println("  PASS\n");

            // ── Test 5: insertOcrLog() — ticketId=0 (no ticket) ───────────
            System.out.println("Test 5: insertOcrLog() — ticketId=0 (no ticket)");
            LicensePlateOcrService.OcrResult noTicketOcr = LicensePlateOcrService.OcrResult.success(
                    "30C-11111", 0.75, "{\"results\":[]}");
            System.out.println("  Input:  staffId=3, ticketId=0, bookingId=null, action='UNKNOWN'"
                    + ", detectedPlate='" + noTicketOcr.getPlate() + "', matchResult='NOT_COMPARED'");

            int ocrId3 = service.insertOcrLog(3, 0, null,
                    "UNKNOWN", null, noTicketOcr, "NOT_COMPARED", "/ocr/test3.jpg");

            System.out.println("  Return: ocr_id=" + ocrId3);
            if (ocrId3 <= 0) {
                System.out.println("  FAIL — expected positive ocr_id for ticketId=0");
                System.exit(1);
            }
            System.out.println("  PASS\n");

            // ── Test 6: insertOcrLog() — OCR error result ──────────────────
            System.out.println("Test 6: insertOcrLog() — OCR error result");
            LicensePlateOcrService.OcrResult errorOcr = LicensePlateOcrService.OcrResult.error(
                    "API timeout after 12 seconds");
            System.out.println("  Input:  staffId=1, ticketId=" + existingTicketId 
                    + ", ocrStatus='OCR_ERROR', errorMessage='" + errorOcr.getErrorMessage() + "'");

            int ocrId4 = service.insertOcrLog(1, existingTicketId,
                    realCtx.bookingId > 0 ? realCtx.bookingId : null,
                    "CHECK_IN", realCtx.expectedPlate, errorOcr, "OCR_UNAVAILABLE", "/ocr/error.jpg");

            System.out.println("  Return: ocr_id=" + ocrId4);
            if (ocrId4 <= 0) {
                System.out.println("  FAIL — expected positive ocr_id for error result");
                System.exit(1);
            }
            System.out.println("  PASS\n");

            // ── Cleanup ──────────────────────────────────────────────────
            cleanup(ocrId, ocrId2, ocrId3, ocrId4);
        }

        System.out.println("=== OcrPersistenceService Pre-Migration Test: ALL PASSED ===");
    }

    private static Integer findExistingTicketId() {
        javax.persistence.EntityManager em = utils.JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            Number id = (Number) em.createNativeQuery(
                    "SELECT TOP 1 ticket_id FROM dbo.Ticket ORDER BY ticket_id DESC")
                    .getSingleResult();
            return id.intValue();
        } catch (Exception e) {
            System.err.println("  Could not query Ticket table: " + e.getMessage());
            return null;
        } finally {
            em.close();
        }
    }

    private static void cleanup(int... ocrIds) {
        javax.persistence.EntityManager em = utils.JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            em.getTransaction().begin();
            for (int id : ocrIds) {
                if (id > 0) {
                    em.createNativeQuery("DELETE FROM dbo.License_plate_ocr_log WHERE ocr_id = ?")
                            .setParameter(1, id)
                            .executeUpdate();
                }
            }
            em.getTransaction().commit();
            System.out.println("  Cleanup: deleted test OCR log entries\n");
        } catch (Exception e) {
            System.err.println("  Cleanup warning: " + e.getMessage());
        } finally {
            em.close();
        }
    }
}
