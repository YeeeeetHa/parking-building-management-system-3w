package utils;

import dao.AuditlogJpaController;
import dao.StaffJpaController;
import dto.Payment;
import dto.PaymentStatusLog;
import dto.Staff;
import java.math.BigDecimal;
import java.util.Date;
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
    private final StaffJpaController staffDao;
    private final AuditlogJpaController auditLogDao;

    @FunctionalInterface
    private interface PaymentAction {
        ValidationResult apply(EntityManager em, Payment payment);
    }

    /**
     * Creates a validation service backed by the given factory.
     */
    public PaymentValidationService(EntityManagerFactory emf) {
        this.emf = emf;
        this.staffDao = new StaffJpaController(emf);
        this.auditLogDao = new AuditlogJpaController(emf);
    }

    // ═══════════════════════════════════════════════════════════
    //  Public API
    // ═══════════════════════════════════════════════════════════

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

        Staff staff = findActiveStaff(staffId);
        if (staff == null) {
            return ValidationResult.failure("STAFF_NOT_ACTIVE", "The staff member is not active.");
        }

        String[] previousStatusRef = new String[1];
        ValidationResult result = executeOnPayment(paymentId, (em, payment) -> {
            PaymentStatus current = PaymentStatus.fromDb(payment.getStatus());
            PaymentStatus target = PaymentStatus.Collected;
            if (!PaymentStatus.isValidTransition(current, target)) {
                return ValidationResult.failure("INVALID_TRANSITION",
                        "Cannot transition from " + current.getDbValue() + " to " + target.getDbValue());
            }

            String previousStatus = payment.getStatus();
            previousStatusRef[0] = previousStatus;
            payment.setStatus(target.getDbValue());
            payment.setCollectedByStaffId(staff);
            payment.setCollectedAmount(collectedAmount);
            em.merge(payment);

            persistHistory(em, payment, previousStatus, target.getDbValue(), staff, collectedAmount,
                    "Cash collected by staff");
            return ValidationResult.success(payment);
        });

        if (result.isSuccess()) {
            recordAuditSafely(staffId, "PAYMENT_COLLECTED", paymentId,
                    "Collected " + collectedAmount + " VND. Status: " + previousStatusRef[0]
                    + " → " + PaymentStatus.Collected.getDbValue());
        }
        return result;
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

        Staff staff = findActiveStaff(staffId);
        if (staff == null) {
            return ValidationResult.failure("STAFF_NOT_ACTIVE", "The staff member is not active.");
        }

        String[] previousStatusRef = new String[1];
        ValidationResult result = executeOnPayment(paymentId, (em, payment) -> {
            PaymentStatus current = PaymentStatus.fromDb(payment.getStatus());
            PaymentStatus target = PaymentStatus.Verified;
            if (!PaymentStatus.isValidTransition(current, target)) {
                return ValidationResult.failure("INVALID_TRANSITION",
                        "Cannot transition from " + current.getDbValue() + " to " + target.getDbValue()
                        + ". Payment must be Collected first.");
            }

            String previousStatus = payment.getStatus();
            previousStatusRef[0] = previousStatus;
            payment.setStatus(target.getDbValue());
            payment.setVerifiedByStaffId(staff);
            payment.setVerificationTime(new Date());
            em.merge(payment);

            persistHistory(em, payment, "TRANSITION", previousStatus, target.getDbValue(), staff,
                    payment.getNetAmount(), "Payment verified by staff");
            return ValidationResult.success(payment);
        });

        if (result.isSuccess()) {
            recordAuditSafely(staffId, "PAYMENT_VERIFIED", paymentId,
                    "Payment verified. Status: " + previousStatusRef[0]
                    + " → " + PaymentStatus.Verified.getDbValue());
        }
        return result;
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
        if (HelperUtils.blank(reason)) {
            return ValidationResult.failure("REASON_REQUIRED", "An override reason is required.");
        }

        Staff staff = findActiveStaff(staffId);
        if (staff == null) {
            return ValidationResult.failure("STAFF_NOT_ACTIVE", "The staff member is not active.");
        }

        String role = staff.getRole();
        if (role == null || !("admin".equalsIgnoreCase(role.trim())
                || "manager".equalsIgnoreCase(role.trim()))) {
            return ValidationResult.failure("FORBIDDEN",
                    "Only Manager and Admin roles can override payment status.");
        }

        PaymentStatus target = PaymentStatus.fromDb(newStatus);
        String trimmedReason = reason.trim();
        String[] previousStatusRef = new String[1];

        ValidationResult result = executeOnPayment(paymentId, (em, payment) -> {
            String previousStatus = payment.getStatus();
            previousStatusRef[0] = previousStatus;

            payment.setStatus(target.getDbValue());
            payment.setNote((payment.getNote() == null ? "" : payment.getNote() + " | ")
                    + "Status overridden by " + staff.getName() + ": " + reason);
            em.merge(payment);

            persistHistory(em, payment, "OVERRIDE", previousStatus, target.getDbValue(), staff,
                    payment.getNetAmount(), trimmedReason);
            return ValidationResult.success(payment);
        });

        if (result.isSuccess()) {
            recordAuditSafely(staffId, "PAYMENT_OVERRIDE", paymentId,
                    "Override: " + previousStatusRef[0] + " → " + target.getDbValue()
                    + " by " + staff.getName() + ". Reason: " + trimmedReason);
        }
        return result;
    }

    // ═══════════════════════════════════════════════════════════
    //  Internal helpers
    // ═══════════════════════════════════════════════════════════

    private Staff findActiveStaff(Integer staffId) {
        Staff staff = staffDao.findStaff(staffId);
        return (staff == null || !"active".equalsIgnoreCase(staff.getStatus())) ? null : staff;
    }

    private ValidationResult executeOnPayment(Integer paymentId, PaymentAction action) {
        EntityManager em = null;
        try {
            em = emf.createEntityManager();
            em.getTransaction().begin();

            Payment payment = em.find(Payment.class, paymentId);
            if (payment == null) {
                rollback(em);
                return ValidationResult.failure("PAYMENT_NOT_FOUND", "Payment record not found.");
            }

            ValidationResult result = action.apply(em, payment);
            if (result.isSuccess()) {
                em.getTransaction().commit();
            } else {
                rollback(em);
            }
            return result;
        } catch (RuntimeException ex) {
            rollback(em);
            throw ex;
        } finally {
            if (em != null && em.isOpen()) em.close();
        }
    }

    private void recordAuditSafely(int staffId, String action, Integer paymentId, String detail) {
        try {
            auditLogDao.record(staffId, action, "Payment", String.valueOf(paymentId), detail);
        } catch (RuntimeException ignored) {
            // Audit log write failures must never abort a committed payment transition.
        }
    }

    private void persistHistory(EntityManager em, Payment payment, String changeType, String previousStatus,
            String newStatus, Staff staff, BigDecimal amount, String note) {
        String prevNorm = (previousStatus == null || previousStatus.trim().isEmpty())
                ? "PENDING" : previousStatus.trim().toUpperCase();
        String newNorm = (newStatus == null || newStatus.trim().isEmpty())
                ? "PENDING" : newStatus.trim().toUpperCase();
        PaymentStatusLog log = new PaymentStatusLog(
                payment, staff, changeType, prevNorm, newNorm,
                amount != null ? amount : BigDecimal.ZERO, note);
        em.persist(log);
    }

    private void persistHistory(EntityManager em, Payment payment, String previousStatus,
            String newStatus, Staff staff, BigDecimal amount, String note) {
        persistHistory(em, payment, "TRANSITION", previousStatus, newStatus, staff, amount, note);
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
}
