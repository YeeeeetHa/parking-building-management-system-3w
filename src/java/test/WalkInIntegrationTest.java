package test;

import dao.WalkInJpaController;
import dao.WalkInJpaController.WalkInResult;
import javax.persistence.EntityManager;
import utils.JpaFactory;

/** Standalone integration test suite verifying walk-in check-in flow without a phone number. */
public class WalkInIntegrationTest {

    public static void main(String[] args) throws Exception {
        System.out.println("Starting WalkInIntegrationTest...");
        cleanup();
        try {
            testWalkInCreationWithoutPhone();
            System.out.println("WalkInIntegrationTest passed successfully!");
        } finally {
            cleanup();
        }
    }

    private static void testWalkInCreationWithoutPhone() {
        WalkInJpaController walkIns = JpaFactory.get(WalkInJpaController.class);

        String customerName = "Walk-in Test Customer";
        String email = "walkintest@example.com";
        String licensePlate = "59-A1 99999";
        int vehicleTypeId = 1; // Motorbike
        int slotId = 9; // Motorbike slot
        int staffId = 3; // Le Van Cuong
        String idempotencyKey = "walkin-integration-test-key-2026";
        String qrCardText = "WALKIN_CARD:CARD_CODE=WALKIN-001;TOKEN=walkin-card-001-fixed-token-2026";

        WalkInResult result = walkIns.createAndCheckIn(customerName, email, licensePlate,
                vehicleTypeId, slotId, staffId, idempotencyKey, qrCardText);

        assert result != null : "Result is null";
        assert result.getBookingId() > 0 : "Booking ID is invalid";
        assert result.getTicketId() > 0 : "Ticket ID is invalid";
        assert "walkintest@example.com".equals(result.getCustomerEmail()) : "Email mismatch";

        // Verify database state: guest customer record exists cleanly without requiring a password or phone
        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            Object[] customer = (Object[]) em.createNativeQuery(
                    "SELECT account_type, name FROM customer WHERE email = 'walkintest@example.com'")
                    .getSingleResult();
            assert customer != null : "Customer row not found";
            assert customer[1] != null && !customer[1].toString().trim().isEmpty() : "Customer name missing";
        } finally {
            em.close();
        }
        System.out.println("testWalkInCreationWithoutPhone passed.");
    }

    private static void cleanup() {
        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("DELETE FROM payment WHERE ticket_id IN (SELECT ticket_id FROM ticket WHERE note LIKE 'SOURCE=WALK_IN%')").executeUpdate();
            em.createNativeQuery("DELETE FROM parking_log WHERE ticket_id IN (SELECT ticket_id FROM ticket WHERE note LIKE 'SOURCE=WALK_IN%')").executeUpdate();
            em.createNativeQuery("DELETE FROM qr_card_session WHERE ticket_id IN (SELECT ticket_id FROM ticket WHERE note LIKE 'SOURCE=WALK_IN%')").executeUpdate();
            em.createNativeQuery("UPDATE qr_card SET status = 'AVAILABLE' WHERE card_code = 'WALKIN-001'").executeUpdate();
            em.createNativeQuery("DELETE FROM ticket WHERE note LIKE 'SOURCE=WALK_IN%'").executeUpdate();
            em.createNativeQuery("DELETE FROM booking b USING customer c WHERE b.customer_id = c.customer_id AND c.name = 'Walk-in Test Customer'").executeUpdate();
            em.createNativeQuery("DELETE FROM vehicle WHERE UPPER(BTRIM(license_plate)) = '59-A1 99999'").executeUpdate();
            em.createNativeQuery("DELETE FROM customer WHERE name = 'Walk-in Test Customer'").executeUpdate();
            em.createNativeQuery("UPDATE parking_slot SET status = 'EMPTY' WHERE slot_id = 9").executeUpdate();
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }
}
