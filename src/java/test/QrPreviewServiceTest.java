package test;

import service.QrPreviewService;
import service.QrPreviewService.PreviewResult;

/**
 * Pre-migration test for QrPreviewService (raw JDBC via DbUtils).
 * Validates loadPreview() before JPA migration.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433
 * with seeded Ticket, Booking, Parking_slot, and Vehicle_type tables.</p>
 */
public class QrPreviewServiceTest {

    public static void main(String[] args) throws Exception {
        System.out.println("=== QrPreviewService Pre-Migration Test ===\n");

        QrPreviewService service = new QrPreviewService();

        // ── Test 1: loadPreview() — non-existent ticket ───────────────────
        System.out.println("Test 1: loadPreview() — non-existent ticket");
        System.out.println("  Input:  ticketId=99999, token='fake', qrCardCode=''");
        PreviewResult result = service.loadPreview(99999, "fake_token", "");
        System.out.println("  Return: " + (result == null ? "null" : "PreviewResult{ticketId=" + result.ticketId + "}"));
        if (result != null) {
            System.out.println("  FAIL — expected null for non-existent ticket");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 2: loadPreview() — find existing ticket ──────────────────
        System.out.println("Test 2: loadPreview() — existing ticket");
        ExistingTicket existing = findExistingTicket();
        if (existing == null) {
            System.out.println("  SKIP — no tickets with bookings found in database\n");
        } else {
            System.out.println("  Input:  ticketId=" + existing.ticketId 
                    + ", token='" + existing.token + "', qrCardCode='TEST_CARD'");
            PreviewResult preview = service.loadPreview(existing.ticketId, existing.token, "TEST_CARD");
            if (preview == null) {
                System.out.println("  FAIL — expected non-null preview for existing ticket");
                System.exit(1);
            }

            System.out.println("  Return: PreviewResult{");
            System.out.println("    ticketId=" + preview.ticketId);
            System.out.println("    bookingId=" + preview.bookingId);
            System.out.println("    slot='" + preview.slot + "'");
            System.out.println("    customerName='" + preview.customerName + "'");
            System.out.println("    licensePlate='" + preview.licensePlate + "'");
            System.out.println("    vehicleType='" + preview.vehicleType + "'");
            System.out.println("    status='" + preview.status + "'");
            System.out.println("    action='" + preview.action + "'");
            System.out.println("    validToken=" + preview.validToken);
            System.out.println("    entryTime='" + preview.entryTime + "'");
            System.out.println("    exitTime='" + preview.exitTime + "'");
            System.out.println("    targetTime='" + preview.targetTime + "'");
            System.out.println("    qrCardCode='" + preview.qrCardCode + "'");
            System.out.println("  }");

            // Validate required fields
            if (preview.ticketId != existing.ticketId) {
                System.out.println("  FAIL — ticketId mismatch");
                System.exit(1);
            }
            if (preview.slot == null || preview.slot.trim().isEmpty()) {
                System.out.println("  FAIL — slot is null or empty");
                System.exit(1);
            }
            if (preview.vehicleType == null || preview.vehicleType.trim().isEmpty()) {
                System.out.println("  FAIL — vehicleType is null or empty");
                System.exit(1);
            }
            if (!"TEST_CARD".equals(preview.qrCardCode)) {
                System.out.println("  FAIL — qrCardCode mismatch, expected 'TEST_CARD'");
                System.exit(1);
            }

            System.out.println("  PASS\n");
        }

        // ── Test 3: loadPreview() — wrong token ───────────────────────────
        System.out.println("Test 3: loadPreview() — wrong token");
        if (existing == null) {
            System.out.println("  SKIP — no tickets found\n");
        } else {
            System.out.println("  Input:  ticketId=" + existing.ticketId 
                    + ", token='WRONG_TOKEN_1234567890123456', qrCardCode=''");
            PreviewResult wrongToken = service.loadPreview(existing.ticketId, "WRONG_TOKEN_1234567890123456", "");
            if (wrongToken == null) {
                System.out.println("  FAIL — expected non-null preview (token validation is separate)");
                System.exit(1);
            }
            System.out.println("  Return: validToken=" + wrongToken.validToken);
            if (wrongToken.validToken) {
                System.out.println("  FAIL — validToken should be false for wrong token");
                System.exit(1);
            }
            System.out.println("  PASS\n");
        }

        System.out.println("=== QrPreviewService Pre-Migration Test: ALL PASSED ===");
    }

    /**
     * Finds an existing ticket with a booking for testing.
     */
    private static ExistingTicket findExistingTicket() {
        javax.persistence.EntityManager em = utils.JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            Object[] row = (Object[]) em.createNativeQuery(
                    "SELECT TOP 1 t.ticket_id, t.ticket_code "
                            + "FROM dbo.Ticket t "
                            + "JOIN dbo.Booking b ON t.booking_id = b.booking_id "
                            + "WHERE t.ticket_code IS NOT NULL AND t.ticket_code <> '' "
                            + "ORDER BY t.ticket_id DESC")
                    .getSingleResult();
            String ticketCode = row[1] != null ? row[1].toString() : "";
            return new ExistingTicket(((Number) row[0]).intValue(),
                    utils.QRUtils.deriveToken(ticketCode));
        } catch (Exception e) {
            System.err.println("  Could not query Ticket table: " + e.getMessage());
            return null;
        } finally {
            em.close();
        }
    }

    private static class ExistingTicket {
        final int ticketId;
        final String token;

        ExistingTicket(int ticketId, String token) {
            this.ticketId = ticketId;
            this.token = token;
        }
    }
}
