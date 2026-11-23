package test;

import dao.BlacklistJpaController;
import dao.BookingJpaController;
import dto.Booking;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import utils.JpaFactory;

/** Read-only smoke test for direct and account-wide blacklist booking gates. */
public class BlacklistAccountGateIntegrationTest {

    public static void main(String[] args) {
        try {
            EntityManagerFactory emf = JpaFactory.getEntityManagerFactory();
            BlacklistJpaController blacklist = new BlacklistJpaController(emf);

            for (BlacklistJpaController.BlacklistRecord record : blacklist.findAll()) {
                require(record.getBlacklistId() > 0,
                        "every blacklist entry must have a positive API identifier");
            }

            require(!blacklist.isCustomerAccountBlacklisted(
                    null, "account-gate-test-missing@example.invalid"),
                    "an unknown account must not be blacklisted");

            EntityManager em = emf.createEntityManager();
            try {
                List rows = em.createNativeQuery(
                        "SELECT TOP 1 c.customer_id, c.email FROM dbo.Customer c WHERE "
                        + "EXISTS (SELECT 1 FROM dbo.Blacklist b WHERE b.email_normalized = "
                        + "LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                        + "OR EXISTS (SELECT 1 FROM dbo.Vehicle v JOIN dbo.Blacklist b "
                        + "ON b.license_plate_normalized = UPPER(REPLACE(REPLACE(REPLACE("
                        + "LTRIM(RTRIM(v.license_plate)), '-', ''), ' ', ''), '.', '')) "
                        + "WHERE v.customer_id = c.customer_id) "
                        + "OR EXISTS (SELECT 1 FROM dbo.Monthly_pass mp JOIN dbo.Blacklist b "
                        + "ON b.license_plate_normalized = UPPER(REPLACE(REPLACE(REPLACE("
                        + "LTRIM(RTRIM(mp.license_plate)), '-', ''), ' ', ''), '.', '')) "
                        + "WHERE mp.customer_id = c.customer_id)")
                        .getResultList();
                if (!rows.isEmpty()) {
                    Object[] account = (Object[]) rows.get(0);
                    require(blacklist.isCustomerAccountBlacklisted(
                            Integer.valueOf(((Number) account[0]).intValue()), String.valueOf(account[1])),
                            "an account containing a blacklisted identifier must be blocked");
                }
            } finally {
                em.close();
            }

            Booking booking = new Booking();
            booking.setSourceType("CUSTOMER");
            booking.setCustomerEmail("tungduongcgz@icloud.com");
            booking.setLicensePlate("99A-99999");
            BookingJpaController bookings = JpaFactory.get(BookingJpaController.class);
            require(bookings.createAdvanceBooking(booking, null, null) == -6,
                    "the transactional booking gate must reject a blacklisted identifier");

            System.out.println("BlacklistAccountGateIntegrationTest: PASS");
        } finally {
            JpaFactory.closeAll();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
