package dao;

import dto.OverstayDebt;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/** Persistence operations and guarded state transitions for overstay debt. */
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
        return withEm(em -> {
            List<OverstayDebt> rows = em.createNamedQuery("OverstayDebt.findByTxnRef", OverstayDebt.class)
                    .setParameter("txnRef", normalized)
                    .setMaxResults(1)
                    .getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    public List<OverstayDebt> findOutstandingByCustomer(int customerId) {
        requirePositiveId(customerId, "customerId");
        return withEm(em -> em.createNamedQuery("OverstayDebt.findOutstandingByCustomer", OverstayDebt.class)
                .setParameter("customerId", Integer.valueOf(customerId))
                .getResultList());
    }

    public List<OverstayDebt> findOutstanding() {
        return queryList(
                "SELECT d FROM OverstayDebt d WHERE d.status = 'PENDING' OR d.status = 'BLACKLISTED' "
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
            int updated = executeUpdate(
                    "UPDATE OverstayDebt d SET d.vnpayTxnRef = ?1 "
                    + "WHERE d.overstayDebtId = ?2 AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')",
                    normalized, Integer.valueOf(debtId));
            evict(debtId);
            return updated == 1;
        } catch (RuntimeException exception) {
            if (isUniqueViolation(exception)) {
                throw new OverstayDebtException("That VNPay transaction reference is already in use.", exception);
            }
            throw exception;
        }
    }

    public boolean markPaid(int debtId) {
        requirePositiveId(debtId, "debtId");
        int updated = executeUpdate(
                "UPDATE OverstayDebt d SET d.status = 'PAID', d.paidAt = ?1 "
                + "WHERE d.overstayDebtId = ?2 AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')",
                new Date(), Integer.valueOf(debtId));
        evict(debtId);
        return updated == 1;
    }

    public boolean markBlacklisted(int debtId, int blacklistId) {
        requirePositiveId(debtId, "debtId");
        requirePositiveId(blacklistId, "blacklistId");
        int updated = executeUpdate(
                "UPDATE OverstayDebt d SET d.status = 'BLACKLISTED', d.blacklistId = ?1 "
                + "WHERE d.overstayDebtId = ?2 AND d.status = 'PENDING'",
                Integer.valueOf(blacklistId), Integer.valueOf(debtId));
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
        emf.getCache().evict(OverstayDebt.class, Integer.valueOf(debtId));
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
            if (message != null && (message.contains("UQ_OverstayDebt_vnpay_txn_ref")
                    || message.contains("2601") || message.contains("2627"))) {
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
