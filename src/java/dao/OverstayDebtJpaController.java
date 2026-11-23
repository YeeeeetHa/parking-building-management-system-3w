package dao;

import dto.OverstayDebt;
import dto.Payment;
import dto.Paymentmethod;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * Persistence operations and guarded state transitions for overstay debt ({@code overstay_debt}).
 */
public class OverstayDebtJpaController extends BaseJpaDao<OverstayDebt, Integer> {

    public OverstayDebtJpaController(EntityManagerFactory emf) {
        super(emf, OverstayDebt.class);
        if (emf == null) {
            throw new IllegalArgumentException("EntityManagerFactory is required.");
        }
    }

    public OverstayDebt findById(int debtId) {
        return debtId <= 0 ? null : super.findById(Integer.valueOf(debtId));
    }

    public List<OverstayDebt> findExpired() {
        return withEm(em -> em.createNamedQuery("OverstayDebt.findExpired", OverstayDebt.class)
                .setParameter("asOf", new Date())
                .getResultList());
    }

    public OverstayDebt findByTxnRef(String txnRef) {
        String normalized = trimToNull(txnRef);
        if (normalized == null) {
            return null;
        }
        return queryFirst(
                "SELECT p.overstayDebt FROM Payment p WHERE p.overstayDebt IS NOT NULL AND p.vnpayTxnRef = ?1",
                OverstayDebt.class, normalized);
    }

    public List<OverstayDebt> findOutstandingByCustomer(int customerId) {
        requirePositiveId(customerId, "customerId");
        return withEm(em -> em.createNamedQuery("OverstayDebt.findOutstandingByCustomer", OverstayDebt.class)
                .setParameter("customerId", Integer.valueOf(customerId))
                .getResultList());
    }

    public List<OverstayDebt> findOutstanding() {
        return queryList(
                "SELECT d FROM OverstayDebt d "
                + "LEFT JOIN FETCH d.booking b LEFT JOIN FETCH b.customer LEFT JOIN FETCH b.vehicle "
                + "LEFT JOIN FETCH d.ticket t LEFT JOIN FETCH t.vehicleId tv LEFT JOIN FETCH tv.customerId "
                + "WHERE d.status = 'PENDING' OR d.status = 'BLACKLISTED' "
                + "ORDER BY d.dueAt, d.overstayDebtId",
                OverstayDebt.class);
    }

    public boolean assignVnpayTxnRef(int debtId, String txnRef) {
        requirePositiveId(debtId, "debtId");
        String normalized = trimToNull(txnRef);
        if (normalized == null) {
            throw new IllegalArgumentException("txnRef is required.");
        }
        if (normalized.length() > 100) {
            throw new IllegalArgumentException("txnRef is too long.");
        }
        try {
            return inTx(em -> {
                OverstayDebt debt = em.find(OverstayDebt.class, Integer.valueOf(debtId));
                if (debt == null || (!"PENDING".equalsIgnoreCase(debt.getStatus())
                        && !"BLACKLISTED".equalsIgnoreCase(debt.getStatus()))) {
                    em.getTransaction().rollback();
                    return Boolean.FALSE;
                }
                Payment existing = queryFirst(em,
                        "SELECT p FROM Payment p WHERE p.overstayDebt.overstayDebtId = ?1 AND p.transactionType = 'CHARGE' ORDER BY p.paymentId DESC",
                        Payment.class, Integer.valueOf(debtId));
                Integer vnpayMethodId = toNullableInt(nativeScalar(em,
                        "SELECT payment_method_id FROM payment_method WHERE UPPER(method_name) = 'VNPAY' LIMIT 1"));
                if (vnpayMethodId == null) {
                    vnpayMethodId = toNullableInt(nativeScalar(em,
                            "INSERT INTO payment_method (method_name, is_active) VALUES ('VNPay', TRUE) RETURNING payment_method_id"));
                }
                if (existing != null) {
                    existing.setVnpayTxnRef(normalized);
                    existing.setPaymentMethodId(em.getReference(Paymentmethod.class, vnpayMethodId));
                    em.merge(existing);
                } else {
                    Payment p = new Payment();
                    p.setOverstayDebt(debt);
                    p.setPaymentMethodId(em.getReference(Paymentmethod.class, vnpayMethodId));
                    p.setRevenueSource("OVERDUE_FEE");
                    p.setTransactionType("CHARGE");
                    p.setVnpayTxnRef(normalized);
                    p.setBaseFee(debt.getAmount());
                    p.setStatus("PENDING");
                    p.setPaymentTime(new Date());
                    p.setNote("Overstay debt VNPay settlement");
                    em.persist(p);
                }
                em.flush();
                evict(debtId);
                return Boolean.TRUE;
            });
        } catch (RuntimeException exception) {
            if (isUniqueViolation(exception)) {
                throw new OverstayDebtException("That VNPay transaction reference is already in use.", exception);
            }
            throw exception;
        }
    }

    public boolean markPaid(int debtId) {
        requirePositiveId(debtId, "debtId");
        int updated = inTx(em -> {
            Date now = new Date();
            int count = executeUpdate(em,
                    "UPDATE OverstayDebt d SET d.status = 'PAID', d.paidAt = ?1 "
                    + "WHERE d.overstayDebtId = ?2 AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')",
                    now, Integer.valueOf(debtId));
            if (count == 1) {
                executeUpdate(em,
                        "UPDATE Payment p SET p.status = 'VERIFIED', p.paymentTime = ?1 "
                        + "WHERE p.overstayDebt.overstayDebtId = ?2 AND p.status = 'PENDING'",
                        now, Integer.valueOf(debtId));
            }
            return count;
        });
        evict(debtId);
        return updated == 1;
    }

    public boolean markBlacklisted(int debtId, int blacklistId) {
        requirePositiveId(debtId, "debtId");
        int updated = executeUpdate(
                "UPDATE OverstayDebt d SET d.status = 'BLACKLISTED' "
                + "WHERE d.overstayDebtId = ?1 AND d.status = 'PENDING'",
                Integer.valueOf(debtId));
        evict(debtId);
        return updated == 1;
    }

    public boolean markCancelled(int debtId) {
        requirePositiveId(debtId, "debtId");
        int updated = executeUpdate(
                "UPDATE OverstayDebt d SET d.status = 'CANCELLED' "
                + "WHERE d.overstayDebtId = ?1 AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')",
                Integer.valueOf(debtId));
        evict(debtId);
        return updated == 1;
    }

    private void evict(int debtId) {
        if (emf != null && emf.getCache() != null) {
            emf.getCache().evict(OverstayDebt.class, Integer.valueOf(debtId));
        }
    }

    private static void requirePositiveId(int value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static boolean isUniqueViolation(RuntimeException exception) {
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && (message.contains("uq_pay_vnpay_ref")
                    || message.contains("23505") || message.contains("duplicate key"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    public static final class OverstayDebtException extends RuntimeException {
        public OverstayDebtException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
