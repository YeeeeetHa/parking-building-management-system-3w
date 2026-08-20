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
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at, "
                    + "b.entry_type, b.source_debt_id "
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

    /**
     * Creates the system-owned blacklist row for an expired overstay debt.
     * Repeated calls for the same debt return the existing row.
     */
    public BlacklistRecord createFinancial(String customerName, String email,
            String licensePlate, String reason, int sourceDebtId) {
        String name = requiredName(customerName);
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        String normalizedReason = normalizeOptional(reason);
        requireIdentifier(normalizedEmail, normalizedPlate);
        if (sourceDebtId <= 0) {
            throw new BlacklistException("INVALID_DEBT_ID", "A valid overstay debt is required.");
        }

        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            List existing = em.createNativeQuery(
                    "SELECT TOP 1 blacklist_id FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE entry_type = 'FINANCIAL' AND source_debt_id = ?")
                    .setParameter(1, sourceDebtId)
                    .getResultList();
            if (!existing.isEmpty()) {
                int existingId = toInt(existing.get(0));
                transaction.commit();
                return findById(existingId);
            }

            Number payable = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Overstay_debt WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE overstay_debt_id = ? AND status IN ('PENDING', 'BLACKLISTED')")
                    .setParameter(1, sourceDebtId)
                    .getSingleResult();
            if (payable == null || payable.longValue() == 0L) {
                throw new BlacklistException("DEBT_NOT_PAYABLE",
                        "The overstay debt does not exist or is no longer payable.");
            }

            Object inserted = em.createNativeQuery(
                    "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, "
                    + "entry_type, source_debt_id, created_by_staff_id, updated_by_staff_id) "
                    + "OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, 'FINANCIAL', ?, NULL, NULL)")
                    .setParameter(1, name)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate)
                    .setParameter(4, normalizedReason)
                    .setParameter(5, sourceDebtId)
                    .getSingleResult();
            int blacklistId = toInt(inserted);
            recordAudit(em, null, "BLACKLIST_AUTO_CREATED", blacklistId,
                    "source_debt_id=" + sourceDebtId + "; email=" + safe(normalizedEmail)
                    + "; license_plate=" + safe(normalizedPlate));
            transaction.commit();
            return findById(blacklistId);
        } catch (BlacklistException exception) {
            rollback(transaction);
            throw exception;
        } catch (RuntimeException exception) {
            rollback(transaction);
            if (isUniqueViolation(exception)) {
                BlacklistRecord existing = findFinancialByDebt(sourceDebtId);
                if (existing != null) return existing;
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "A financial blacklist row already exists for this debt.");
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /** Removes only the FINANCIAL row associated with the supplied debt. */
    public boolean removeFinancialByDebt(int sourceDebtId) {
        if (sourceDebtId <= 0) {
            throw new BlacklistException("INVALID_DEBT_ID", "A valid overstay debt is required.");
        }
        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            List rows = em.createNativeQuery(
                    "SELECT TOP 1 blacklist_id, email, license_plate FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE entry_type = 'FINANCIAL' AND source_debt_id = ?")
                    .setParameter(1, sourceDebtId)
                    .getResultList();
            if (rows.isEmpty()) {
                transaction.rollback();
                return false;
            }

            Object[] row = (Object[]) rows.get(0);
            int blacklistId = toInt(row[0]);
            int deleted = em.createNativeQuery(
                    "DELETE FROM dbo.Blacklist WHERE blacklist_id = ? "
                    + "AND entry_type = 'FINANCIAL' AND source_debt_id = ?")
                    .setParameter(1, blacklistId)
                    .setParameter(2, sourceDebtId)
                    .executeUpdate();
            if (deleted != 1) {
                transaction.rollback();
                return false;
            }

            recordAudit(em, null, "BLACKLIST_AUTO_REMOVED", blacklistId,
                    "source_debt_id=" + sourceDebtId + "; email=" + safe(string(row[1]))
                    + "; license_plate=" + safe(string(row[2])));
            transaction.commit();
            return true;
        } catch (RuntimeException exception) {
            rollback(transaction);
            throw exception;
        } finally {
            em.close();
        }
    }

    public BlacklistRecord findFinancialByDebt(int sourceDebtId) {
        if (sourceDebtId <= 0) return null;
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT TOP 1 b.blacklist_id, b.customer_name, b.email, b.license_plate, b.reason, "
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at, "
                    + "b.entry_type, b.source_debt_id "
                    + "FROM dbo.Blacklist b "
                    + "LEFT JOIN dbo.Staff creator ON creator.staff_id = b.created_by_staff_id "
                    + "LEFT JOIN dbo.Staff updater ON updater.staff_id = b.updated_by_staff_id "
                    + "WHERE b.entry_type = 'FINANCIAL' AND b.source_debt_id = ?")
                    .setParameter(1, sourceDebtId)
                    .getResultList();
            return rows.isEmpty() ? null : toRecord((Object[]) rows.get(0));
        } finally {
            em.close();
        }
    }

    public BlacklistRecord findMatch(String email, String licensePlate) {
        return findMatch(email, licensePlate, null);
    }

    /** Finds only an auto-created unpaid-fee restriction for the identifiers. */
    public BlacklistRecord findFinancialMatch(String email, String licensePlate) {
        return findMatch(email, licensePlate, "FINANCIAL");
    }

    private BlacklistRecord findMatch(String email, String licensePlate, String entryType) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        if (normalizedEmail == null && normalizedPlate == null) {
            return null;
        }
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT TOP 1 b.blacklist_id, b.customer_name, b.email, b.license_plate, b.reason, "
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at, "
                    + "b.entry_type, b.source_debt_id "
                    + "FROM dbo.Blacklist b "
                    + "LEFT JOIN dbo.Staff creator ON creator.staff_id = b.created_by_staff_id "
                    + "LEFT JOIN dbo.Staff updater ON updater.staff_id = b.updated_by_staff_id "
                    + "WHERE ((? IS NOT NULL AND b.email_normalized = ?) "
                    + "OR (? IS NOT NULL AND b.license_plate_normalized = ?)) "
                    + "AND (? IS NULL OR b.entry_type = ?) "
                    + "ORDER BY b.blacklist_id")
                    .setParameter(1, normalizedEmail)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate == null ? null : plateKey(normalizedPlate))
                    .setParameter(4, normalizedPlate == null ? null : plateKey(normalizedPlate))
                    .setParameter(5, entryType)
                    .setParameter(6, entryType)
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

    /**
     * Returns whether an account is blocked through its email or any vehicle
     * plate currently associated with it. The email fallback also protects
     * account bookings when a valid session is unavailable but the submitted
     * email still identifies an existing customer.
     */
    public boolean isCustomerAccountBlacklisted(Integer customerId, String email) {
        String normalizedEmail = normalizeEmail(email);
        if (customerId == null && normalizedEmail == null) {
            return false;
        }
        EntityManager em = emf.createEntityManager();
        try {
            Number count = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Customer c WHERE "
                    + "((? IS NOT NULL AND c.customer_id = ?) "
                    + "OR (? IS NOT NULL AND LOWER(LTRIM(RTRIM(c.email))) = ?)) AND ("
                    + "EXISTS (SELECT 1 FROM dbo.Blacklist b WHERE b.email_normalized = "
                    + "LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Vehicle v JOIN dbo.Blacklist b "
                    + "ON b.license_plate_normalized = UPPER(REPLACE(REPLACE(REPLACE("
                    + "LTRIM(RTRIM(v.license_plate)), '-', ''), ' ', ''), '.', '')) "
                    + "WHERE v.customer_id = c.customer_id) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Monthly_pass mp JOIN dbo.Blacklist b "
                    + "ON b.license_plate_normalized = UPPER(REPLACE(REPLACE(REPLACE("
                    + "LTRIM(RTRIM(mp.license_plate)), '-', ''), ' ', ''), '.', '')) "
                    + "WHERE mp.customer_id = c.customer_id))")
                    .setParameter(1, customerId)
                    .setParameter(2, customerId)
                    .setParameter(3, normalizedEmail)
                    .setParameter(4, normalizedEmail)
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
                    + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at, "
                    + "b.entry_type, b.source_debt_id "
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

    /**
     * Returns blacklist reports visible to the caller. Reviewers pass null to
     * see the full queue; gate staff pass their staff id and only see reports
     * they submitted.
     */
    public List<BlacklistReportRecord> findReports(Integer reporterStaffId) {
        EntityManager em = emf.createEntityManager();
        try {
            String sql = "SELECT r.report_id, r.customer_name, r.email, r.license_plate, r.reason, "
                    + "r.evidence_url, r.booking_id, r.status, r.reported_by_staff_id, reporter.name, "
                    + "r.created_at, r.reviewed_by_staff_id, reviewer.name, r.reviewed_at, "
                    + "r.review_note, r.blacklist_id "
                    + "FROM dbo.Blacklist_report r "
                    + "LEFT JOIN dbo.Staff reporter ON reporter.staff_id = r.reported_by_staff_id "
                    + "LEFT JOIN dbo.Staff reviewer ON reviewer.staff_id = r.reviewed_by_staff_id ";
            if (reporterStaffId != null) {
                sql += "WHERE r.reported_by_staff_id = ? ";
            }
            sql += "ORDER BY CASE WHEN r.status = 'PENDING' THEN 0 ELSE 1 END, r.created_at DESC, r.report_id DESC";
            javax.persistence.Query query = em.createNativeQuery(sql);
            if (reporterStaffId != null) {
                query.setParameter(1, reporterStaffId);
            }
            List rows = query.getResultList();
            List<BlacklistReportRecord> reports = new ArrayList<BlacklistReportRecord>();
            for (Object value : rows) {
                reports.add(toReportRecord((Object[]) value));
            }
            return reports;
        } finally {
            em.close();
        }
    }

    /** Creates a pending report without immediately blocking the identifiers. */
    public BlacklistReportRecord createReport(String customerName, String email, String licensePlate,
            String reason, String evidenceUrl, Integer bookingId, int reporterStaffId) {
        String name = requiredName(customerName);
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        String normalizedReason = normalizeOptional(reason);
        String normalizedEvidence = normalizeOptional(evidenceUrl);
        requireIdentifier(normalizedEmail, normalizedPlate);
        if (normalizedReason == null) {
            throw new BlacklistException("REASON_REQUIRED", "A violation reason is required.");
        }

        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            if (bookingId != null) {
                Number bookingExists = (Number) em.createNativeQuery(
                        "SELECT COUNT(1) FROM dbo.Booking WHERE booking_id = ?")
                        .setParameter(1, bookingId)
                        .getSingleResult();
                if (bookingExists == null || bookingExists.intValue() == 0) {
                    throw new BlacklistException("BOOKING_NOT_FOUND", "The referenced booking was not found.");
                }
            }
            Number duplicate = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Blacklist_report WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE status = 'PENDING' AND ((? IS NOT NULL AND email_normalized = ?) "
                    + "OR (? IS NOT NULL AND license_plate_normalized = ?))")
                    .setParameter(1, normalizedEmail)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate == null ? null : plateKey(normalizedPlate))
                    .setParameter(4, normalizedPlate == null ? null : plateKey(normalizedPlate))
                    .getSingleResult();
            if (duplicate != null && duplicate.longValue() > 0L) {
                throw new BlacklistException("DUPLICATE_PENDING_REPORT",
                        "A pending report already exists for that email or license plate.");
            }
            Object value = em.createNativeQuery(
                    "INSERT INTO dbo.Blacklist_report (customer_name, email, license_plate, reason, "
                    + "evidence_url, booking_id, reported_by_staff_id) "
                    + "OUTPUT INSERTED.report_id VALUES (?, ?, ?, ?, ?, ?, ?)")
                    .setParameter(1, name)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate)
                    .setParameter(4, normalizedReason)
                    .setParameter(5, normalizedEvidence)
                    .setParameter(6, bookingId)
                    .setParameter(7, reporterStaffId)
                    .getSingleResult();
            int reportId = toInt(value);
            recordReportAudit(em, reporterStaffId, "BLACKLIST_REPORT_CREATED", reportId,
                    "email=" + safe(normalizedEmail) + "; license_plate=" + safe(normalizedPlate)
                    + "; booking_id=" + (bookingId == null ? "" : bookingId));
            transaction.commit();
            return findReportById(reportId);
        } catch (BlacklistException exception) {
            rollback(transaction);
            throw exception;
        } catch (RuntimeException exception) {
            rollback(transaction);
            if (isPendingReportUniqueViolation(exception)) {
                throw new BlacklistException("DUPLICATE_PENDING_REPORT",
                        "A pending report already exists for that email or license plate.");
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Reviews a pending report atomically. Approval creates (or links to) the
     * official blacklist entry before the report is marked approved.
     */
    public BlacklistReportRecord reviewReport(int reportId, boolean approve,
            String reviewNote, int reviewerStaffId) {
        String normalizedNote = normalizeOptional(reviewNote);
        if (!approve && normalizedNote == null) {
            throw new BlacklistException("REVIEW_NOTE_REQUIRED", "A rejection reason is required.");
        }
        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            List rows = em.createNativeQuery(
                    "SELECT customer_name, email, license_plate, reason, status "
                    + "FROM dbo.Blacklist_report WITH (UPDLOCK, HOLDLOCK) WHERE report_id = ?")
                    .setParameter(1, reportId)
                    .getResultList();
            if (rows.isEmpty()) {
                throw new BlacklistException("REPORT_NOT_FOUND", "Blacklist report was not found.");
            }
            Object[] report = (Object[]) rows.get(0);
            String status = string(report[4]);
            if (!"PENDING".equalsIgnoreCase(status)) {
                throw new BlacklistException("REPORT_ALREADY_REVIEWED",
                        "This report has already been reviewed.");
            }

            Integer blacklistId = null;
            if (approve) {
                String email = normalizeEmail(string(report[1]));
                String plate = normalizePlate(string(report[2]));
                List existing = em.createNativeQuery(
                        "SELECT TOP 1 blacklist_id FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE (? IS NOT NULL AND email_normalized = ?) "
                        + "OR (? IS NOT NULL AND license_plate_normalized = ?) ORDER BY blacklist_id")
                        .setParameter(1, email)
                        .setParameter(2, email)
                        .setParameter(3, plate == null ? null : plateKey(plate))
                        .setParameter(4, plate == null ? null : plateKey(plate))
                        .getResultList();
                if (!existing.isEmpty()) {
                    blacklistId = Integer.valueOf(toInt(existing.get(0)));
                } else {
                    Object inserted = em.createNativeQuery(
                            "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, "
                            + "created_by_staff_id, updated_by_staff_id) "
                            + "OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, ?, ?)")
                            .setParameter(1, string(report[0]))
                            .setParameter(2, email)
                            .setParameter(3, plate)
                            .setParameter(4, string(report[3]))
                            .setParameter(5, reviewerStaffId)
                            .setParameter(6, reviewerStaffId)
                            .getSingleResult();
                    blacklistId = Integer.valueOf(toInt(inserted));
                    recordAudit(em, reviewerStaffId, "BLACKLIST_CREATED_FROM_REPORT", blacklistId.intValue(),
                            "report_id=" + reportId + "; email=" + safe(email)
                            + "; license_plate=" + safe(plate));
                }
            }

            em.createNativeQuery(
                    "UPDATE dbo.Blacklist_report SET status = ?, reviewed_by_staff_id = ?, "
                    + "reviewed_at = SYSDATETIME(), review_note = ?, blacklist_id = ? WHERE report_id = ?")
                    .setParameter(1, approve ? "APPROVED" : "REJECTED")
                    .setParameter(2, reviewerStaffId)
                    .setParameter(3, normalizedNote)
                    .setParameter(4, blacklistId)
                    .setParameter(5, reportId)
                    .executeUpdate();
            recordReportAudit(em, reviewerStaffId,
                    approve ? "BLACKLIST_REPORT_APPROVED" : "BLACKLIST_REPORT_REJECTED",
                    reportId, "blacklist_id=" + (blacklistId == null ? "" : blacklistId)
                    + "; review_note=" + safe(normalizedNote));
            transaction.commit();
            return findReportById(reportId);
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

    public BlacklistReportRecord findReportById(int reportId) {
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT r.report_id, r.customer_name, r.email, r.license_plate, r.reason, "
                    + "r.evidence_url, r.booking_id, r.status, r.reported_by_staff_id, reporter.name, "
                    + "r.created_at, r.reviewed_by_staff_id, reviewer.name, r.reviewed_at, "
                    + "r.review_note, r.blacklist_id FROM dbo.Blacklist_report r "
                    + "LEFT JOIN dbo.Staff reporter ON reporter.staff_id = r.reported_by_staff_id "
                    + "LEFT JOIN dbo.Staff reviewer ON reviewer.staff_id = r.reviewed_by_staff_id "
                    + "WHERE r.report_id = ?")
                    .setParameter(1, reportId)
                    .getResultList();
            return rows.isEmpty() ? null : toReportRecord((Object[]) rows.get(0));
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

    private void recordAudit(EntityManager em, Integer staffId, String action, int blacklistId, String detail) {
        em.createNativeQuery(
                "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, 'Blacklist', ?, ?, SYSDATETIME())")
                .setParameter(1, staffId)
                .setParameter(2, action)
                .setParameter(3, String.valueOf(blacklistId))
                .setParameter(4, detail)
                .executeUpdate();
    }

    private void recordReportAudit(EntityManager em, int staffId, String action, int reportId, String detail) {
        em.createNativeQuery(
                "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, 'BlacklistReport', ?, ?, SYSDATETIME())")
                .setParameter(1, staffId)
                .setParameter(2, action)
                .setParameter(3, String.valueOf(reportId))
                .setParameter(4, detail)
                .executeUpdate();
    }

    private BlacklistRecord toRecord(Object[] row) {
        return new BlacklistRecord(toInt(row[0]), string(row[1]), string(row[2]), string(row[3]),
                string(row[4]), nullableInt(row[5]), string(row[6]), date(row[7]),
                nullableInt(row[8]), string(row[9]), date(row[10]), string(row[11]),
                nullableInt(row[12]));
    }

    private BlacklistReportRecord toReportRecord(Object[] row) {
        return new BlacklistReportRecord(toInt(row[0]), string(row[1]), string(row[2]), string(row[3]),
                string(row[4]), string(row[5]), nullableInt(row[6]), string(row[7]),
                nullableInt(row[8]), string(row[9]), date(row[10]), nullableInt(row[11]),
                string(row[12]), date(row[13]), string(row[14]), nullableInt(row[15]));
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

    private boolean isPendingReportUniqueViolation(RuntimeException exception) {
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && (message.contains("UQ_BlacklistReport_PendingEmail")
                    || message.contains("UQ_BlacklistReport_PendingPlate"))) {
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
        private final String entryType;
        private final Integer sourceDebtId;

        public BlacklistRecord(int blacklistId, String customerName, String email, String licensePlate,
                String reason, Integer createdByStaffId, String createdByName, Date createdAt,
                Integer updatedByStaffId, String updatedByName, Date updatedAt,
                String entryType, Integer sourceDebtId) {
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
            this.entryType = entryType;
            this.sourceDebtId = sourceDebtId;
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
        public String getEntryType() { return entryType; }
        public Integer getSourceDebtId() { return sourceDebtId; }
    }

    public static final class BlacklistReportRecord {
        private final int reportId;
        private final String customerName;
        private final String email;
        private final String licensePlate;
        private final String reason;
        private final String evidenceUrl;
        private final Integer bookingId;
        private final String status;
        private final Integer reportedByStaffId;
        private final String reportedByName;
        private final Date createdAt;
        private final Integer reviewedByStaffId;
        private final String reviewedByName;
        private final Date reviewedAt;
        private final String reviewNote;
        private final Integer blacklistId;

        public BlacklistReportRecord(int reportId, String customerName, String email,
                String licensePlate, String reason, String evidenceUrl, Integer bookingId,
                String status, Integer reportedByStaffId, String reportedByName, Date createdAt,
                Integer reviewedByStaffId, String reviewedByName, Date reviewedAt,
                String reviewNote, Integer blacklistId) {
            this.reportId = reportId;
            this.customerName = customerName;
            this.email = email;
            this.licensePlate = licensePlate;
            this.reason = reason;
            this.evidenceUrl = evidenceUrl;
            this.bookingId = bookingId;
            this.status = status;
            this.reportedByStaffId = reportedByStaffId;
            this.reportedByName = reportedByName;
            this.createdAt = createdAt;
            this.reviewedByStaffId = reviewedByStaffId;
            this.reviewedByName = reviewedByName;
            this.reviewedAt = reviewedAt;
            this.reviewNote = reviewNote;
            this.blacklistId = blacklistId;
        }

        public int getReportId() { return reportId; }
        public String getCustomerName() { return customerName; }
        public String getEmail() { return email; }
        public String getLicensePlate() { return licensePlate; }
        public String getReason() { return reason; }
        public String getEvidenceUrl() { return evidenceUrl; }
        public Integer getBookingId() { return bookingId; }
        public String getStatus() { return status; }
        public Integer getReportedByStaffId() { return reportedByStaffId; }
        public String getReportedByName() { return reportedByName; }
        public Date getCreatedAt() { return createdAt; }
        public Integer getReviewedByStaffId() { return reviewedByStaffId; }
        public String getReviewedByName() { return reviewedByName; }
        public Date getReviewedAt() { return reviewedAt; }
        public String getReviewNote() { return reviewNote; }
        public Integer getBlacklistId() { return blacklistId; }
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
