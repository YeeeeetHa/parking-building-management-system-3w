package dao;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityTransaction;

/**
 * Data access and matching rules for customers blocked from parking services.
 * Email matching is case-insensitive and license plates are compared without
 * punctuation so the same vehicle cannot bypass the rule through formatting.
 */
public class BlacklistJpaController implements Serializable {

    private final EntityManagerFactory emf;

    public BlacklistJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public List<BlacklistRecord> findAll() {
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT b.blacklist_id, b.customer_name, b.email, b.license_plate, b.reason, "
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at "
                    + "FROM dbo.Blacklist b "
                    + "LEFT JOIN dbo.Staff creator ON creator.staff_id = b.created_by_staff_id "
                    + "LEFT JOIN dbo.Staff updater ON updater.staff_id = b.updated_by_staff_id "
                    + "ORDER BY b.updated_at DESC, b.blacklist_id DESC")
                    .getResultList();
            List<BlacklistRecord> records = new ArrayList<BlacklistRecord>();
            for (Object value : rows) {
                Object[] row = (Object[]) value;
                records.add(toRecord(row));
            }
            return records;
        } finally {
            em.close();
        }
    }

    public BlacklistRecord create(String customerName, String email, String licensePlate,
            String reason, int staffId) {
        String name = requiredName(customerName);
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        String normalizedReason = normalizeOptional(reason);
        requireIdentifier(normalizedEmail, normalizedPlate);

        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            ensureIdentifiersAvailable(em, normalizedEmail, normalizedPlate, null);
            Object value = em.createNativeQuery(
                    "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, created_by_staff_id, updated_by_staff_id) "
                    + "OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, ?, ?)")
                    .setParameter(1, name)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate)
                    .setParameter(4, normalizedReason)
                    .setParameter(5, staffId)
                    .setParameter(6, staffId)
                    .getSingleResult();
            int id = toInt(value);
            recordAudit(em, staffId, "BLACKLIST_CREATED", id,
                    "email=" + safe(normalizedEmail) + "; license_plate=" + safe(normalizedPlate));
            transaction.commit();
            return findById(id);
        } catch (BlacklistException exception) {
            rollback(transaction);
            throw exception;
        } catch (RuntimeException exception) {
            rollback(transaction);
            if (isUniqueViolation(exception)) {
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "That email or license plate is already on the blacklist.");
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    public BlacklistRecord update(int blacklistId, String customerName, String email,
            String licensePlate, String reason, int staffId) {
        String name = requiredName(customerName);
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        String normalizedReason = normalizeOptional(reason);
        requireIdentifier(normalizedEmail, normalizedPlate);

        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            Number exists = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE blacklist_id = ?")
                    .setParameter(1, blacklistId)
                    .getSingleResult();
            if (exists == null || exists.intValue() == 0) {
                throw new BlacklistException("NOT_FOUND", "Blacklist entry was not found.");
            }
            ensureIdentifiersAvailable(em, normalizedEmail, normalizedPlate, Integer.valueOf(blacklistId));
            em.createNativeQuery(
                    "UPDATE dbo.Blacklist SET customer_name = ?, email = ?, license_plate = ?, reason = ?, "
                    + "updated_by_staff_id = ?, updated_at = SYSDATETIME() WHERE blacklist_id = ?")
                    .setParameter(1, name)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate)
                    .setParameter(4, normalizedReason)
                    .setParameter(5, staffId)
                    .setParameter(6, blacklistId)
                    .executeUpdate();
            recordAudit(em, staffId, "BLACKLIST_UPDATED", blacklistId,
                    "email=" + safe(normalizedEmail) + "; license_plate=" + safe(normalizedPlate));
            transaction.commit();
            return findById(blacklistId);
        } catch (BlacklistException exception) {
            rollback(transaction);
            throw exception;
        } catch (RuntimeException exception) {
            rollback(transaction);
            if (isUniqueViolation(exception)) {
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "That email or license plate is already on the blacklist.");
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    public boolean delete(int blacklistId, int staffId) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            List rows = em.createNativeQuery(
                    "SELECT email, license_plate FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE blacklist_id = ?")
                    .setParameter(1, blacklistId)
                    .getResultList();
            if (rows.isEmpty()) {
                transaction.rollback();
                return false;
            }
            Object[] identifiers = (Object[]) rows.get(0);
            em.createNativeQuery("DELETE FROM dbo.Blacklist WHERE blacklist_id = ?")
                    .setParameter(1, blacklistId)
                    .executeUpdate();
            recordAudit(em, staffId, "BLACKLIST_REMOVED", blacklistId,
                    "email=" + safe(string(identifiers[0])) + "; license_plate=" + safe(string(identifiers[1])));
            transaction.commit();
            return true;
        } catch (RuntimeException exception) {
            rollback(transaction);
            throw exception;
        } finally {
            em.close();
        }
    }

    public BlacklistRecord findMatch(String email, String licensePlate) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        if (normalizedEmail == null && normalizedPlate == null) {
            return null;
        }
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT TOP 1 b.blacklist_id, b.customer_name, b.email, b.license_plate, b.reason, "
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at "
                    + "FROM dbo.Blacklist b "
                    + "LEFT JOIN dbo.Staff creator ON creator.staff_id = b.created_by_staff_id "
                    + "LEFT JOIN dbo.Staff updater ON updater.staff_id = b.updated_by_staff_id "
                    + "WHERE (? IS NOT NULL AND b.email_normalized = ?) "
                    + "OR (? IS NOT NULL AND b.license_plate_normalized = ?) "
                    + "ORDER BY b.blacklist_id")
                    .setParameter(1, normalizedEmail)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate == null ? null : plateKey(normalizedPlate))
                    .setParameter(4, normalizedPlate == null ? null : plateKey(normalizedPlate))
                    .getResultList();
            return rows.isEmpty() ? null : toRecord((Object[]) rows.get(0));
        } finally {
            em.close();
        }
    }

    public boolean isEmailBlacklisted(String email) {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail == null) {
            return false;
        }
        EntityManager em = emf.createEntityManager();
        try {
            Number count = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Blacklist WHERE email_normalized = ?")
                    .setParameter(1, normalizedEmail)
                    .getSingleResult();
            return count != null && count.longValue() > 0L;
        } finally {
            em.close();
        }
    }

    public boolean isLicensePlateBlacklisted(String licensePlate) {
        String normalizedPlate = normalizePlate(licensePlate);
        if (normalizedPlate == null) {
            return false;
        }
        EntityManager em = emf.createEntityManager();
        try {
            Number count = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Blacklist WHERE license_plate_normalized = ?")
                    .setParameter(1, plateKey(normalizedPlate))
                    .getSingleResult();
            return count != null && count.longValue() > 0L;
        } finally {
            em.close();
        }
    }

    public BlacklistRecord findById(int blacklistId) {
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT b.blacklist_id, b.customer_name, b.email, b.license_plate, b.reason, "
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at "
                    + "FROM dbo.Blacklist b "
                    + "LEFT JOIN dbo.Staff creator ON creator.staff_id = b.created_by_staff_id "
                    + "LEFT JOIN dbo.Staff updater ON updater.staff_id = b.updated_by_staff_id "
                    + "WHERE b.blacklist_id = ?")
                    .setParameter(1, blacklistId)
                    .getResultList();
            return rows.isEmpty() ? null : toRecord((Object[]) rows.get(0));
        } finally {
            em.close();
        }
    }

    private void ensureIdentifiersAvailable(EntityManager em, String email, String plate, Integer excludedId) {
        String sql = "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE "
                + "((? IS NOT NULL AND email_normalized = ?) OR "
                + "(? IS NOT NULL AND license_plate_normalized = ?))";
        if (excludedId != null) {
            sql += " AND blacklist_id <> ?";
        }
        javax.persistence.Query query = em.createNativeQuery(sql)
                .setParameter(1, email)
                .setParameter(2, email)
                .setParameter(3, plate == null ? null : plateKey(plate))
                .setParameter(4, plate == null ? null : plateKey(plate));
        if (excludedId != null) {
            query.setParameter(5, excludedId);
        }
        Number count = (Number) query.getSingleResult();
        if (count != null && count.longValue() > 0L) {
            throw new BlacklistException("DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    private void recordAudit(EntityManager em, int staffId, String action, int blacklistId, String detail) {
        em.createNativeQuery(
                "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, 'Blacklist', ?, ?, SYSDATETIME())")
                .setParameter(1, staffId)
                .setParameter(2, action)
                .setParameter(3, String.valueOf(blacklistId))
                .setParameter(4, detail)
                .executeUpdate();
    }

    private BlacklistRecord toRecord(Object[] row) {
        return new BlacklistRecord(toInt(row[0]), string(row[1]), string(row[2]), string(row[3]),
                string(row[4]), nullableInt(row[5]), string(row[6]), date(row[7]),
                nullableInt(row[8]), string(row[9]), date(row[10]));
    }

    private String requiredName(String value) {
        String name = normalizeOptional(value);
        if (name == null) {
            throw new BlacklistException("INVALID_NAME", "Customer name is required.");
        }
        return name;
    }

    private void requireIdentifier(String email, String plate) {
        if (email == null && plate == null) {
            throw new BlacklistException("IDENTIFIER_REQUIRED",
                    "Enter at least an email address or a license plate.");
        }
    }

    public static String normalizeEmail(String value) {
        String normalized = normalizeOptional(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    public static String normalizePlate(String value) {
        String normalized = normalizeOptional(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    public static String plateKey(String value) {
        String normalized = normalizePlate(value);
        return normalized == null ? null : normalized.replaceAll("[^A-Z0-9]", "");
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private boolean isUniqueViolation(RuntimeException exception) {
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && (message.contains("UQ_Blacklist_Email")
                    || message.contains("UQ_Blacklist_LicensePlate") || message.contains("2601")
                    || message.contains("2627"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void rollback(EntityTransaction transaction) {
        if (transaction != null && transaction.isActive()) {
            transaction.rollback();
        }
    }

    private int toInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : Integer.parseInt(value.toString());
    }

    private Integer nullableInt(Object value) {
        return value == null ? null : Integer.valueOf(toInt(value));
    }

    private Date date(Object value) {
        return value instanceof Date ? (Date) value : null;
    }

    private String string(Object value) {
        return value == null ? null : value.toString();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    public static final class BlacklistRecord {
        private final int blacklistId;
        private final String customerName;
        private final String email;
        private final String licensePlate;
        private final String reason;
        private final Integer createdByStaffId;
        private final String createdByName;
        private final Date createdAt;
        private final Integer updatedByStaffId;
        private final String updatedByName;
        private final Date updatedAt;

        public BlacklistRecord(int blacklistId, String customerName, String email, String licensePlate,
                String reason, Integer createdByStaffId, String createdByName, Date createdAt,
                Integer updatedByStaffId, String updatedByName, Date updatedAt) {
            this.blacklistId = blacklistId;
            this.customerName = customerName;
            this.email = email;
            this.licensePlate = licensePlate;
            this.reason = reason;
            this.createdByStaffId = createdByStaffId;
            this.createdByName = createdByName;
            this.createdAt = createdAt;
            this.updatedByStaffId = updatedByStaffId;
            this.updatedByName = updatedByName;
            this.updatedAt = updatedAt;
        }

        public int getBlacklistId() { return blacklistId; }
        public String getCustomerName() { return customerName; }
        public String getEmail() { return email; }
        public String getLicensePlate() { return licensePlate; }
        public String getReason() { return reason; }
        public Integer getCreatedByStaffId() { return createdByStaffId; }
        public String getCreatedByName() { return createdByName; }
        public Date getCreatedAt() { return createdAt; }
        public Integer getUpdatedByStaffId() { return updatedByStaffId; }
        public String getUpdatedByName() { return updatedByName; }
        public Date getUpdatedAt() { return updatedAt; }
    }

    public static final class BlacklistException extends RuntimeException {
        private final String code;

        public BlacklistException(String code, String message) {
            super(message);
            this.code = code;
        }

        public String getCode() { return code; }
    }
}
