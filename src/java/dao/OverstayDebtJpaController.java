package dao;

import dto.OverstayDebt;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityTransaction;

/** Persistence operations and guarded state transitions for overstay debt. */
public class OverstayDebtJpaController implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Set<String> VALID_STATUSES = new HashSet<String>(Arrays.asList(
            "PENDING", "PAID", "BLACKLISTED", "CANCELLED"));

    private final EntityManagerFactory emf;

    public OverstayDebtJpaController(EntityManagerFactory emf) {
        if (emf == null) throw new IllegalArgumentException("EntityManagerFactory is required.");
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public OverstayDebt create(OverstayDebt debt) {
        validateForCreate(debt);
        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            em.persist(debt);
            em.flush();
            transaction.commit();
            return debt;
        } catch (RuntimeException exception) {
            rollback(transaction);
            if (isUniqueViolation(exception)) {
                throw new OverstayDebtException("DUPLICATE_DEBT",
                        "An overstay debt already exists for this booking or VNPay reference.", exception);
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    public OverstayDebt create(int bookingId, Integer ticketId, Integer customerId,
            String customerName, String customerEmail, String licensePlate,
            BigDecimal amount, Date dueAt) {
        OverstayDebt debt = new OverstayDebt();
        debt.setBookingId(Integer.valueOf(bookingId));
        debt.setTicketId(ticketId);
        debt.setCustomerId(customerId);
        debt.setCustomerName(customerName);
        debt.setCustomerEmail(customerEmail);
        debt.setLicensePlate(licensePlate);
        BigDecimal finalAmount = amount;
        if (finalAmount != null && finalAmount.compareTo(BigDecimal.ZERO) > 0 && finalAmount.compareTo(new BigDecimal("10000")) < 0) {
            finalAmount = new BigDecimal("10000");
        }
        debt.setAmount(finalAmount);
        debt.setDueAt(dueAt);
        debt.setStatus("PENDING");
        return create(debt);
    }

    public OverstayDebt findById(int debtId) {
        if (debtId <= 0) return null;
        EntityManager em = getEntityManager();
        try {
            return em.find(OverstayDebt.class, Integer.valueOf(debtId));
        } finally {
            em.close();
        }
    }

    public List<OverstayDebt> findPending() {
        EntityManager em = getEntityManager();
        try {
            return em.createNamedQuery("OverstayDebt.findPending", OverstayDebt.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<OverstayDebt> findExpired() {
        return findExpired(new Date());
    }

    public List<OverstayDebt> findExpired(Date asOf) {
        EntityManager em = getEntityManager();
        try {
            return em.createNamedQuery("OverstayDebt.findExpired", OverstayDebt.class)
                    .setParameter("asOf", asOf == null ? new Date() : asOf)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public OverstayDebt findByTxnRef(String txnRef) {
        String normalized = trimToNull(txnRef);
        if (normalized == null) return null;
        EntityManager em = getEntityManager();
        try {
            List<OverstayDebt> rows = em.createNamedQuery(
                    "OverstayDebt.findByTxnRef", OverstayDebt.class)
                    .setParameter("txnRef", normalized)
                    .setMaxResults(1)
                    .getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    public List<OverstayDebt> findByCustomer(int customerId) {
        requirePositiveId(customerId, "customerId");
        EntityManager em = getEntityManager();
        try {
            return em.createNamedQuery("OverstayDebt.findByCustomer", OverstayDebt.class)
                    .setParameter("customerId", Integer.valueOf(customerId))
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<OverstayDebt> findOutstandingByCustomer(int customerId) {
        requirePositiveId(customerId, "customerId");
        EntityManager em = getEntityManager();
        try {
            return em.createNamedQuery(
                    "OverstayDebt.findOutstandingByCustomer", OverstayDebt.class)
                    .setParameter("customerId", Integer.valueOf(customerId))
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /** Returns every currently payable debt for the staff restriction view. */
    public List<OverstayDebt> findOutstanding() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT d FROM OverstayDebt d "
                    + "WHERE d.status = 'PENDING' OR d.status = 'BLACKLISTED' "
                    + "ORDER BY d.dueAt, d.overstayDebtId",
                    OverstayDebt.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /** Stores the VNPay reference while the debt remains payable. */
    public boolean assignVnpayTxnRef(int debtId, String txnRef) {
        requirePositiveId(debtId, "debtId");
        String normalized = trimToNull(txnRef);
        if (normalized == null) throw new IllegalArgumentException("txnRef is required.");
        if (normalized.length() > 100) throw new IllegalArgumentException("txnRef is too long.");

        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            int updated = em.createQuery(
                    "UPDATE OverstayDebt d SET d.vnpayTxnRef = :txnRef "
                    + "WHERE d.overstayDebtId = :debtId "
                    + "AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')")
                    .setParameter("txnRef", normalized)
                    .setParameter("debtId", Integer.valueOf(debtId))
                    .executeUpdate();
            transaction.commit();
            evict(debtId);
            return updated == 1;
        } catch (RuntimeException exception) {
            rollback(transaction);
            if (isUniqueViolation(exception)) {
                throw new OverstayDebtException("DUPLICATE_TXN_REF",
                        "That VNPay transaction reference is already in use.", exception);
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /** Marks a payable debt as paid; repeated callbacks return false. */
    public boolean markPaid(int debtId) {
        requirePositiveId(debtId, "debtId");
        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            int updated = em.createQuery(
                    "UPDATE OverstayDebt d SET d.status = 'PAID', d.paidAt = :paidAt "
                    + "WHERE d.overstayDebtId = :debtId "
                    + "AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')")
                    .setParameter("paidAt", new Date())
                    .setParameter("debtId", Integer.valueOf(debtId))
                    .executeUpdate();
            transaction.commit();
            evict(debtId);
            return updated == 1;
        } catch (RuntimeException exception) {
            rollback(transaction);
            throw exception;
        } finally {
            em.close();
        }
    }

    /** Links the financial blacklist created for an expired pending debt. */
    public boolean markBlacklisted(int debtId, int blacklistId) {
        requirePositiveId(debtId, "debtId");
        requirePositiveId(blacklistId, "blacklistId");
        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            int updated = em.createQuery(
                    "UPDATE OverstayDebt d SET d.status = 'BLACKLISTED', d.blacklistId = :blacklistId "
                    + "WHERE d.overstayDebtId = :debtId AND d.status = 'PENDING'")
                    .setParameter("blacklistId", Integer.valueOf(blacklistId))
                    .setParameter("debtId", Integer.valueOf(debtId))
                    .executeUpdate();
            transaction.commit();
            evict(debtId);
            return updated == 1;
        } catch (RuntimeException exception) {
            rollback(transaction);
            throw exception;
        } finally {
            em.close();
        }
    }

    public boolean markCancelled(int debtId) {
        requirePositiveId(debtId, "debtId");
        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            int updated = em.createQuery(
                    "UPDATE OverstayDebt d SET d.status = 'CANCELLED' "
                    + "WHERE d.overstayDebtId = :debtId "
                    + "AND (d.status = 'PENDING' OR d.status = 'BLACKLISTED')")
                    .setParameter("debtId", Integer.valueOf(debtId))
                    .executeUpdate();
            transaction.commit();
            evict(debtId);
            return updated == 1;
        } catch (RuntimeException exception) {
            rollback(transaction);
            throw exception;
        } finally {
            em.close();
        }
    }

    private void validateForCreate(OverstayDebt debt) {
        if (debt == null) throw new IllegalArgumentException("debt is required.");
        if (debt.getBookingId() == null || debt.getBookingId().intValue() <= 0) {
            throw new IllegalArgumentException("bookingId must be positive.");
        }
        String name = trimToNull(debt.getCustomerName());
        String plate = trimToNull(debt.getLicensePlate());
        if (name == null) throw new IllegalArgumentException("customerName is required.");
        if (plate == null) throw new IllegalArgumentException("licensePlate is required.");
        if (debt.getAmount() == null || debt.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero.");
        }
        if (debt.getDueAt() == null) throw new IllegalArgumentException("dueAt is required.");

        String status = trimToNull(debt.getStatus());
        status = status == null ? "PENDING" : status.toUpperCase(Locale.ROOT);
        if (!VALID_STATUSES.contains(status)) {
            throw new IllegalArgumentException("Unsupported debt status: " + status);
        }

        debt.setCustomerName(name);
        debt.setCustomerEmail(BlacklistJpaController.normalizeEmail(debt.getCustomerEmail()));
        debt.setLicensePlate(BlacklistJpaController.normalizePlate(plate));
        debt.setStatus(status);
        debt.setVnpayTxnRef(trimToNull(debt.getVnpayTxnRef()));
        if (debt.getCreatedAt() == null) debt.setCreatedAt(new Date());
    }

    private void evict(int debtId) {
        emf.getCache().evict(OverstayDebt.class, Integer.valueOf(debtId));
    }

    private void requirePositiveId(int value, String field) {
        if (value <= 0) throw new IllegalArgumentException(field + " must be positive.");
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private boolean isUniqueViolation(RuntimeException exception) {
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && (message.contains("UQ_OverstayDebt_booking")
                    || message.contains("UQ_OverstayDebt_vnpay_txn_ref")
                    || message.contains("2601") || message.contains("2627"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void rollback(EntityTransaction transaction) {
        if (transaction != null && transaction.isActive()) transaction.rollback();
    }

    public static final class OverstayDebtException extends RuntimeException {
        private final String code;

        public OverstayDebtException(String code, String message, Throwable cause) {
            super(message, cause);
            this.code = code;
        }

        public String getCode() { return code; }
    }
}
