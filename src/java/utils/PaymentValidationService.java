package utils;

import dao.PaymentJpaController;
import dao.StaffJpaController;
import dto.Payment;
import dto.PaymentStatusHistory;
import dto.PaymentStatusOverride;
import dto.Staff;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;

/**
 * PaymentValidationService — centralized payment verification used by ALL
 * checkout paths (QR scan checkout and manual staff checkout).
 *
 * <h3>Core guarantees</h3>
 * <ul>
 *   <li>No checkout path can bypass required payment verification.</li>
 *   <li>Unauthorized staff cannot verify or override payments.</li>
 *   <li>Every action is attributable (staff, timestamp, amount, reason).</li>
 * </ul>
 *
 * <h3>Cash payment state machine</h3>
 * <pre>
 *   Pending  →  Collected  →  Verified (allows checkout)
 * </pre>
 *
 * <h3>VNPay payments</h3>
 * Set directly to {@code Verified} by the payment gateway callback;
 * they bypass the cash collection flow entirely.
 */
public class PaymentValidationService {

    private final EntityManagerFactory emf;
    private final PaymentJpaController paymentDao;
    private final StaffJpaController staffDao;
    private final AuditlogHelper auditLog;

    /**
     * Creates a validation service backed by the given factory.
     */
    public PaymentValidationService(EntityManagerFactory emf) {
        this.emf = emf;
        this.paymentDao = new PaymentJpaController(emf);
        this.staffDao = new StaffJpaController(emf);
        this.auditLog = new AuditlogHelper(emf);
    }

    // ═══════════════════════════════════════════════════════════
    //  Public API
    // ═══════════════════════════════════════════════════════════

    /**
     * Validates that a payment is in a state that allows checkout.
     * Called by both QR checkout and manual checkout paths.
     *
     * @param paymentId the payment to validate
     * @return a {@link ValidationResult} indicating success or the reason for rejection
     */
    public ValidationResult validateForCheckout(Integer paymentId) {
        if (paymentId == null) {
            return ValidationResult.failure("PAYMENT_NOT_FOUND", "No payment record exists for this ticket.");
        }
        Payment payment = paymentDao.findPayment(paymentId);
        if (payment == null) {
            return ValidationResult.failure("PAYMENT_NOT_FOUND", "Payment record not found.");
        }
        PaymentStatus status = PaymentStatus.fromDb(payment.getStatus());
        if (!status.allowsCheckout()) {
            return ValidationResult.failure("PAYMENT_NOT_VERIFIED",
                    "Payment must be Verified before checkout. Current status: " + status.getDbValue());
        }
        return ValidationResult.success(payment);
    }

    /**
     * Records cash collection by a staff member.
     * Transitions the payment from {@code Pending} to {@code Collected}.
     *
     * @param paymentId        the payment identifier
     * @param staffId          the staff member collecting cash
     * @param collectedAmount  the amount of cash received
     * @return a {@link ValidationResult} with the updated payment
     */
    public ValidationResult collectCash(Integer paymentId, Integer staffId, BigDecimal collectedAmount) {
        if (paymentId == null || staffId == null) {
            return ValidationResult.failure("INVALID_PARAMETERS", "Payment ID and staff ID are required.");
        }
        if (collectedAmount == null || collectedAmount.signum() <= 0) {
            return ValidationResult.failure("INVALID_AMOUNT", "Collected amount must be positive.");
        }

        Staff staff = staffDao.findStaff(staffId);
        if (staff == null || !"active".equalsIgnoreCase(staff.getStatus())) {
            return ValidationResult.failure("STAFF_NOT_ACTIVE", "The staff member is not active.");
        }

        EntityManager em = null;
        try {
            em = emf.createEntityManager();
            em.getTransaction().begin();

            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                rollback(em);
                return ValidationResult.failure("PAYMENT_NOT_FOUND", "Payment record not found.");
            }

            PaymentStatus current = PaymentStatus.fromDb(payment.getStatus());
            PaymentStatus target = PaymentStatus.Collected;

            if (!PaymentStatus.isValidTransition(current, target)) {
                rollback(em);
                return ValidationResult.failure("INVALID_TRANSITION",
                        "Cannot transition from " + current.getDbValue() + " to " + target.getDbValue());
            }

            String previousStatus = payment.getStatus();
            payment.setStatus(target.getDbValue());
            payment.setCollectedByStaffId(staff);
            payment.setCollectedAmount(collectedAmount);

            em.merge(payment);

            // Record status history
            persistHistory(em, payment, previousStatus, target.getDbValue(), staff, collectedAmount,
                    "Cash collected by staff");

            em.getTransaction().commit();

            auditLog.record(staffId, "PAYMENT_COLLECTED", "Payment", String.valueOf(paymentId),
                    "Collected " + collectedAmount + " VND. Status: " + previousStatus + " → " + target.getDbValue());

            return ValidationResult.success(payment);

        } catch (RuntimeException ex) {
            rollback(em);
            throw ex;
        } finally {
            if (em != null && em.isOpen()) em.close();
        }
    }

    /**
     * Verifies a payment that has been collected.
     * Transitions from {@code Collected} to {@code Verified}.
     * Only after this call can checkout proceed.
     *
     * @param paymentId the payment identifier
     * @param staffId   the staff member confirming the payment
     * @return a {@link ValidationResult} with the updated payment
     */
    public ValidationResult verifyPayment(Integer paymentId, Integer staffId) {
        if (paymentId == null || staffId == null) {
            return ValidationResult.failure("INVALID_PARAMETERS", "Payment ID and staff ID are required.");
        }

        Staff staff = staffDao.findStaff(staffId);
        if (staff == null || !"active".equalsIgnoreCase(staff.getStatus())) {
            return ValidationResult.failure("STAFF_NOT_ACTIVE", "The staff member is not active.");
        }

        EntityManager em = null;
        try {
            em = emf.createEntityManager();
            em.getTransaction().begin();

            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                rollback(em);
                return ValidationResult.failure("PAYMENT_NOT_FOUND", "Payment record not found.");
            }

            PaymentStatus current = PaymentStatus.fromDb(payment.getStatus());
            PaymentStatus target = PaymentStatus.Verified;

            if (!PaymentStatus.isValidTransition(current, target)) {
                rollback(em);
                return ValidationResult.failure("INVALID_TRANSITION",
                        "Cannot transition from " + current.getDbValue() + " to " + target.getDbValue()
                        + ". Payment must be Collected first.");
            }

            String previousStatus = payment.getStatus();
            Date now = new Date();
            payment.setStatus(target.getDbValue());
            payment.setVerifiedByStaffId(staff);
            payment.setVerificationTime(now);

            em.merge(payment);

            // Record status history
            persistHistory(em, payment, previousStatus, target.getDbValue(), staff,
                    payment.getFinalAmount(), "Payment verified by staff");

            em.getTransaction().commit();

            auditLog.record(staffId, "PAYMENT_VERIFIED", "Payment", String.valueOf(paymentId),
                    "Payment verified. Status: " + previousStatus + " → " + target.getDbValue());

            return ValidationResult.success(payment);

        } catch (RuntimeException ex) {
            rollback(em);
            throw ex;
        } finally {
            if (em != null && em.isOpen()) em.close();
        }
    }

    /**
     * Overrides a payment status. Restricted to Manager and Admin roles only.
     * Every override requires a mandatory reason and is fully audited.
     *
     * @param paymentId    the payment identifier
     * @param staffId      the staff member performing the override
     * @param newStatus    the target payment status
     * @param reason       mandatory reason for the override
     * @return a {@link ValidationResult} with the updated payment
     */
    public ValidationResult overridePaymentStatus(Integer paymentId, Integer staffId,
            String newStatus, String reason) {
        if (paymentId == null || staffId == null) {
            return ValidationResult.failure("INVALID_PARAMETERS", "Payment ID and staff ID are required.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            return ValidationResult.failure("REASON_REQUIRED", "An override reason is required.");
        }

        Staff staff = staffDao.findStaff(staffId);
        if (staff == null || !"active".equalsIgnoreCase(staff.getStatus())) {
            return ValidationResult.failure("STAFF_NOT_ACTIVE", "The staff member is not active.");
        }

        // Role check: only Manager and Admin can override
        String role = staff.getRole();
        if (role == null || !("admin".equalsIgnoreCase(role.trim())
                || "manager".equalsIgnoreCase(role.trim()))) {
            return ValidationResult.failure("FORBIDDEN",
                    "Only Manager and Admin roles can override payment status.");
        }

        PaymentStatus target = PaymentStatus.fromDb(newStatus);
        if (target == null) {
            return ValidationResult.failure("INVALID_STATUS", "Unknown payment status: " + newStatus);
        }

        EntityManager em = null;
        try {
            em = emf.createEntityManager();
            em.getTransaction().begin();

            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                rollback(em);
                return ValidationResult.failure("PAYMENT_NOT_FOUND", "Payment record not found.");
            }

            PaymentStatus current = PaymentStatus.fromDb(payment.getStatus());
            String previousStatus = payment.getStatus();

            // Update payment status
            payment.setStatus(target.getDbValue());
            payment.setNote((payment.getNote() == null ? "" : payment.getNote() + " | ")
                    + "Status overridden by " + staff.getName() + ": " + reason);
            em.merge(payment);

            // Record status history
            persistHistory(em, payment, previousStatus, target.getDbValue(), staff,
                    payment.getFinalAmount(), "OVERRIDE: " + reason);

            // Record override audit
            PaymentStatusOverride override = new PaymentStatusOverride(
                    payment, staff, previousStatus, target.getDbValue(), reason.trim());
            em.persist(override);

            em.getTransaction().commit();

            auditLog.record(staffId, "PAYMENT_OVERRIDE", "Payment", String.valueOf(paymentId),
                    "Override: " + previousStatus + " → " + target.getDbValue()
                    + " by " + staff.getName() + ". Reason: " + reason.trim());

            return ValidationResult.success(payment);

        } catch (RuntimeException ex) {
            rollback(em);
            throw ex;
        } finally {
            if (em != null && em.isOpen()) em.close();
        }
    }

    /**
     * Convenience method: looks up a payment by ticket ID.
     *
     * @param ticketId the ticket identifier
     * @return the payment, or null if none exists
     */
    public Payment findPaymentByTicket(Integer ticketId) {
        if (ticketId == null) return null;
        EntityManager em = null;
        try {
            em = emf.createEntityManager();
            List<Payment> results = em.createQuery(
                    "SELECT p FROM Payment p WHERE p.ticketId.ticketId = :ticketId", Payment.class)
                    .setParameter("ticketId", ticketId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            if (em != null && em.isOpen()) em.close();
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Internal helpers
    // ═══════════════════════════════════════════════════════════

    private void persistHistory(EntityManager em, Payment payment, String previousStatus,
            String newStatus, Staff staff, BigDecimal amount, String note) {
        PaymentStatusHistory history = new PaymentStatusHistory();
        history.setPaymentId(payment);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setStaffId(staff);
        history.setAmount(amount != null ? amount : BigDecimal.ZERO);
        history.setNote(note);
        history.setCreatedAt(new Date());
        em.persist(history);
    }

    private void rollback(EntityManager em) {
        if (em != null && em.getTransaction().isActive()) {
            em.getTransaction().rollback();
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  Result type
    // ═══════════════════════════════════════════════════════════

    /**
     * Result wrapper for all validation service operations.
     */
    public static final class ValidationResult {
        private final boolean success;
        private final String errorCode;
        private final String message;
        private final Payment payment;

        private ValidationResult(boolean success, String errorCode, String message, Payment payment) {
            this.success = success;
            this.errorCode = errorCode;
            this.message = message;
            this.payment = payment;
        }

        public static ValidationResult success(Payment payment) {
            return new ValidationResult(true, null, "OK", payment);
        }

        public static ValidationResult failure(String errorCode, String message) {
            return new ValidationResult(false, errorCode, message, null);
        }

        public boolean isSuccess() { return success; }
        public String getErrorCode() { return errorCode; }
        public String getMessage() { return message; }
        public Payment getPayment() { return payment; }
    }

    /**
     * Lightweight audit-log helper that writes to Audit_log via native SQL
     * (avoids the full JPA entity lifecycle overhead).
     */
    private static final class AuditlogHelper {
        private final EntityManagerFactory emf;

        AuditlogHelper(EntityManagerFactory emf) {
            this.emf = emf;
        }

        void record(int staffId, String action, String targetType, String targetId, String detail) {
            EntityManager em = null;
            try {
                em = emf.createEntityManager();
                em.getTransaction().begin();
                em.createNativeQuery(
                        "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, SYSDATETIME())")
                        .setParameter(1, staffId)
                        .setParameter(2, action)
                        .setParameter(3, targetType)
                        .setParameter(4, targetId)
                        .setParameter(5, detail)
                        .executeUpdate();
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                rollbackSilent(em);
            } finally {
                if (em != null && em.isOpen()) em.close();
            }
        }

        private void rollbackSilent(EntityManager em) {
            try {
                if (em != null && em.getTransaction().isActive()) em.getTransaction().rollback();
            } catch (RuntimeException ignored) { }
        }
    }
}
