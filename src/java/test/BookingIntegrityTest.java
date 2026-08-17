package test;

import dao.BookingJpaController;
import dto.Booking;
import dto.Parkingslot;
import dto.Vehicletype;
import java.math.BigDecimal;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.persistence.EntityManager;
import utils.CaptchaStore;
import utils.JpaFactory;
import utils.RateLimiter;

/**
 * Standalone integration test suite verifying the correctness of all Booking Integrity enforcements:
 * - Rate Limiting (IP and Customer metrics)
 * - Captcha Store (generation, evaluation, single-use token constraints)
 * - Overlapping license plates (license plate overlap)
 * - Overlapping customer slots (multiple slots per customer)
 * - Active bookings limits
 * - Concurrent Race condition safety (verifying lock exclusivity under load)
 */
public class BookingIntegrityTest {

    public static void main(String[] args) throws Exception {
        System.out.println("Starting BookingIntegrityTest...");

        testRateLimiter();
        testCaptchaStore();
        testBookingIntegrityEnforcements();

        System.out.println("BookingIntegrityTest passed successfully!");
    }

    private static void testRateLimiter() {
        System.out.println("Running RateLimiter tests...");
        RateLimiter limiter = RateLimiter.getInstance();

        String ip = "192.168.1.99";
        int allowedIpRequests = requestsBeforeLimit(limiter, ip, null);
        if (allowedIpRequests < 1) throw new AssertionError("IP was limited before its first request");

        String email = "testlimit@example.com";
        int allowedCustomerRequests = requestsBeforeLimit(limiter, null, email);
        if (allowedCustomerRequests < 1) throw new AssertionError("Customer was limited before the first request");

        System.out.println("RateLimiter tests passed.");
    }

    private static int requestsBeforeLimit(RateLimiter limiter, String ip, String email) {
        for (int request = 0; request < 1000; request++) {
            if (limiter.isRateLimited(ip, email, null)) return request;
        }
        throw new AssertionError("Rate limiter did not block within 1000 requests");
    }

    private static void testCaptchaStore() {
        System.out.println("Running CaptchaStore tests...");
        CaptchaStore store = CaptchaStore.getInstance();

        CaptchaStore.CaptchaInfo info = store.generateCaptcha();
        assert info.getToken() != null : "Token is null";
        assert info.getQuestion() != null : "Question is null";

        String q = info.getQuestion();
        String answer;
        if (q.contains("+")) {
            int a = Integer.parseInt(q.split("\\+")[0].trim());
            int b = Integer.parseInt(q.split("\\+")[1].replace("=", "").replace("?", "").trim());
            answer = String.valueOf(a + b);
        } else if (q.contains("-")) {
            int a = Integer.parseInt(q.split("-")[0].trim());
            int b = Integer.parseInt(q.split("-")[1].replace("=", "").replace("?", "").trim());
            answer = String.valueOf(a - b);
        } else {
            throw new AssertionError("Unsupported CAPTCHA operation format: " + q);
        }

        if (!store.verifyCaptcha(info.getToken(), answer)) {
            throw new AssertionError("Captcha verification failed for correct answer: " + answer);
        }

        if (store.verifyCaptcha(info.getToken(), answer)) {
            throw new AssertionError("Captcha token was reused successfully when it must be single use");
        }

        System.out.println("CaptchaStore tests passed.");
    }

    private static void testBookingIntegrityEnforcements() throws Exception {
        System.out.println("Running BookingJpaController integrity enforcement tests...");
        BookingJpaController bookingDao = JpaFactory.getBookingController();

        int testSlotId = 1;
        int testVehicleTypeId = 2; // Sedan/Car

        cleanupTestBookings();
        try {

        Date now = new Date();
        Date arrival = new Date(now.getTime() + 2 * 3600 * 1000L);
        Date departure = new Date(now.getTime() + 4 * 3600 * 1000L);

        // 1. Create base booking
        Booking b1 = createMockBooking(testSlotId, testVehicleTypeId, arrival, departure, "test_plate_1", "test@example.com", "0987654321");
        int res1 = bookingDao.createAdvanceBooking(b1, null, null);
        if (res1 <= 0) {
            throw new AssertionError("Failed to create base test booking. Code: " + res1);
        }

        // 2. Test license plate overlap check
        Booking b2 = createMockBooking(testSlotId, testVehicleTypeId, arrival, departure, "test_plate_1", "other@example.com", "0912345678");
        int res2 = bookingDao.createAdvanceBooking(b2, null, null);
        if (res2 != -2) {
            throw new AssertionError("License plate overlap validation failed. Expected -2 (conflict), got: " + res2);
        }

        // 3. Test customer overlap check (same email/phone during same window)
        Booking b3 = createMockBooking(testSlotId + 1, testVehicleTypeId, arrival, departure, "test_plate_2", "test@example.com", "0987654321");
        int res3 = bookingDao.createAdvanceBooking(b3, null, null);
        if (res3 != -4) {
            throw new AssertionError("Customer time overlap validation failed. Expected -4 (conflict), got: " + res3);
        }

        // 4. Test active bookings limit (limit is 5)
        int createdCount = 1;
        for (int i = 2; i <= 6; i++) {
            Booking bLimit = createMockBooking(testSlotId + i, testVehicleTypeId, 
                    new Date(now.getTime() + (i * 10) * 3600 * 1000L), 
                    new Date(now.getTime() + (i * 10 + 2) * 3600 * 1000L), 
                    "test_plate_" + i, "test@example.com", "0987654321");
            int resLimit = bookingDao.createAdvanceBooking(bLimit, null, null);
            if (resLimit > 0) {
                createdCount++;
            } else if (resLimit == -3) {
                if (createdCount != 5) {
                    throw new AssertionError("Active bookings limit blocked at count " + createdCount + " instead of 5");
                }
                break;
            } else {
                throw new AssertionError("Unexpected response code when testing active limit: " + resLimit);
            }
        }

        // 5. Test Concurrent Lock Safety (Race Condition Test)
        System.out.println("Running concurrent race condition checks...");
        cleanupTestBookings();

        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        final AtomicInteger successCount = new AtomicInteger(0);
        final AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    Booking concurrentBooking = createMockBooking(testSlotId, testVehicleTypeId, arrival, departure, 
                            "plate_conc_" + index, "conc_" + index + "@example.com", "090000000" + index);
                    int res = bookingDao.createAdvanceBooking(concurrentBooking, null, null);
                    if (res > 0) {
                        successCount.incrementAndGet();
                    } else {
                        failureCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        System.out.println("Concurrency results: Success=" + successCount.get() + ", Failures=" + failureCount.get());
        if (successCount.get() != 1) {
            throw new AssertionError("Concurrency lock safety check failed: Expected exactly 1 success, got " + successCount.get());
        }

        System.out.println("BookingJpaController integrity enforcements passed.");
        } finally {
            cleanupTestBookings();
        }
    }

    private static Booking createMockBooking(int slotId, int vtId, Date arrival, Date departure, String plate, String email, String phone) {
        Booking b = new Booking();
        b.setCustomerName("Test Customer");
        b.setCustomerPhone(phone);
        b.setCustomerEmail(email);
        b.setLicensePlate(plate);

        Vehicletype vt = new Vehicletype();
        vt.setVehicleTypeId(vtId);
        b.setVehicleTypeId(vt);

        Parkingslot ps = new Parkingslot();
        ps.setSlotId(slotId);
        b.setSlotId(ps);

        b.setTargetTime(arrival);
        b.setDepartureTime(departure);
        b.setPaymentMethod("Cash");
        b.setOverstayPenalty(BigDecimal.ZERO);
        b.setCreatedAt(new Date());
        return b;
    }

    private static void cleanupTestBookings() throws Exception {
        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            em.getTransaction().begin();
            em.createQuery("DELETE FROM Booking b WHERE b.customerName = :customerName")
                    .setParameter("customerName", "Test Customer")
                    .executeUpdate();
            em.getTransaction().commit();
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }
}
