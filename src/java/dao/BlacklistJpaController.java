package dao;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Data access and matching rules for customers blocked from parking services.
 */
public class BlacklistJpaController extends BaseJpaDao<Object, Integer> {

    private static final String BLACKLIST_SELECT =
            "SELECT b.blacklist_id, b.customer_name, b.email, b.license_plate, b.reason, "
            + "b.created_by_staff_id, creator.name, b.created_at, b.updated_by_staff_id, updater.name, b.updated_at, "
            + "b.entry_type, b.source_debt_id "
            + "FROM dbo.Blacklist b "
            + "LEFT JOIN dbo.Staff creator ON creator.staff_id = b.created_by_staff_id "
            + "LEFT JOIN dbo.Staff updater ON updater.staff_id = b.updated_by_staff_id ";

    private static final String REPORT_SELECT =
            "SELECT r.report_id, r.customer_name, r.email, r.license_plate, r.reason, "
            + "r.evidence_url, r.booking_id, r.status, r.reported_by_staff_id, reporter.name, "
            + "r.created_at, r.reviewed_by_staff_id, reviewer.name, r.reviewed_at, "
            + "r.review_note, r.blacklist_id "
            + "FROM dbo.Blacklist_report r "
            + "LEFT JOIN dbo.Staff reporter ON reporter.staff_id = r.reported_by_staff_id "
            + "LEFT JOIN dbo.Staff reviewer ON reviewer.staff_id = r.reviewed_by_staff_id ";

    public BlacklistJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public List<BlacklistRecord> findAll() {
        List<Object[]> rows = nativeRows(BLACKLIST_SELECT + "ORDER BY b.updated_at DESC, b.blacklist_id DESC");
        List<BlacklistRecord> records = new ArrayList<BlacklistRecord>(rows.size());
        for (Object[] row : rows) {
            records.add(toRecord(row));
        }
        return records;
    }

    public BlacklistRecord create(String customerName, String email, String licensePlate,
            String reason, int staffId) {
        String name = requiredName(customerName);
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        String normalizedReason = normalizeOptional(reason);
        requireIdentifier(normalizedEmail, normalizedPlate);

        try {
            int id = inTx(em -> {
                ensureIdentifiersAvailable(em, normalizedEmail, normalizedPlate, null);
                int createdId = toInt(nativeScalar(em,
                        "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, created_by_staff_id, updated_by_staff_id) "
                        + "OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, ?, ?)",
                        name, normalizedEmail, normalizedPlate, normalizedReason, staffId, staffId));
                recordAudit(em, staffId, "BLACKLIST", "BLACKLIST_CREATED", createdId,
                        "email=" + safe(normalizedEmail) + "; license_plate=" + safe(normalizedPlate));
                return createdId;
            });
            return findById(id);
        } catch (BlacklistException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (isUniqueViolation(ex)) {
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "That email or license plate is already on the blacklist.");
            }
            throw ex;
        }
    }

    public BlacklistRecord update(int blacklistId, String customerName, String email,
            String licensePlate, String reason, int staffId) {
        String name = requiredName(customerName);
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        String normalizedReason = normalizeOptional(reason);
        requireIdentifier(normalizedEmail, normalizedPlate);

        try {
            inTxVoid(em -> {
                if (toInt(nativeScalar(em,
                        "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE blacklist_id = ?",
                        blacklistId)) == 0) {
                    throw new BlacklistException("NOT_FOUND", "Blacklist entry was not found.");
                }
                ensureIdentifiersAvailable(em, normalizedEmail, normalizedPlate, Integer.valueOf(blacklistId));
                nativeUpdate(em,
                        "UPDATE dbo.Blacklist SET customer_name = ?, email = ?, license_plate = ?, reason = ?, "
                        + "updated_by_staff_id = ?, updated_at = SYSDATETIME() WHERE blacklist_id = ?",
                        name, normalizedEmail, normalizedPlate, normalizedReason, staffId, blacklistId);
                recordAudit(em, staffId, "BLACKLIST", "BLACKLIST_UPDATED", blacklistId,
                        "email=" + safe(normalizedEmail) + "; license_plate=" + safe(normalizedPlate));
            });
            return findById(blacklistId);
        } catch (BlacklistException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (isUniqueViolation(ex)) {
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "That email or license plate is already on the blacklist.");
            }
            throw ex;
        }
    }

    public boolean delete(int blacklistId, int staffId) {
        return inTx(em -> {
            Object[] identifiers = nativeSingleRow(em,
                    "SELECT email, license_plate FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE blacklist_id = ?",
                    blacklistId);
            if (identifiers == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            nativeUpdate(em, "DELETE FROM dbo.Blacklist WHERE blacklist_id = ?", blacklistId);
            recordAudit(em, staffId, "BLACKLIST", "BLACKLIST_REMOVED", blacklistId,
                    "email=" + safe(toNullableStr(identifiers[0])) + "; license_plate=" + safe(toNullableStr(identifiers[1])));
            return Boolean.TRUE;
        });
    }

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

        try {
            int blacklistId = inTx(em -> {
                Integer existingId = toNullableInt(nativeScalar(em,
                        "SELECT TOP 1 blacklist_id FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE entry_type = 'FINANCIAL' AND source_debt_id = ?",
                        sourceDebtId));
                if (existingId != null) {
                    return existingId.intValue();
                }
                long payable = toLong(nativeScalar(em,
                        "SELECT COUNT(1) FROM dbo.Overstay_debt WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE overstay_debt_id = ? AND status IN ('PENDING', 'BLACKLISTED')",
                        sourceDebtId));
                if (payable == 0L) {
                    throw new BlacklistException("DEBT_NOT_PAYABLE",
                            "The overstay debt does not exist or is no longer payable.");
                }
                int createdId = toInt(nativeScalar(em,
                        "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, "
                        + "entry_type, source_debt_id, created_by_staff_id, updated_by_staff_id) "
                        + "OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, 'FINANCIAL', ?, NULL, NULL)",
                        name, normalizedEmail, normalizedPlate, normalizedReason, sourceDebtId));
                recordAudit(em, null, "BLACKLIST", "BLACKLIST_AUTO_CREATED", createdId,
                        "source_debt_id=" + sourceDebtId + "; email=" + safe(normalizedEmail)
                        + "; license_plate=" + safe(normalizedPlate));
                return createdId;
            });
            return findById(blacklistId);
        } catch (BlacklistException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (isUniqueViolation(ex)) {
                BlacklistRecord existing = findFinancialByDebt(sourceDebtId);
                if (existing != null) {
                    return existing;
                }
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "A financial blacklist row already exists for this debt.");
            }
            throw ex;
        }
    }

    public boolean removeFinancialByDebt(int sourceDebtId) {
        if (sourceDebtId <= 0) {
            throw new BlacklistException("INVALID_DEBT_ID", "A valid overstay debt is required.");
        }
        return inTx(em -> {
            Object[] row = nativeSingleRow(em,
                    "SELECT TOP 1 blacklist_id, email, license_plate FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE entry_type = 'FINANCIAL' AND source_debt_id = ?",
                    sourceDebtId);
            if (row == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            int blacklistId = toInt(row[0]);
            if (nativeUpdate(em, "DELETE FROM dbo.Blacklist WHERE blacklist_id = ? "
                    + "AND entry_type = 'FINANCIAL' AND source_debt_id = ?", blacklistId, sourceDebtId) != 1) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            recordAudit(em, null, "BLACKLIST", "BLACKLIST_AUTO_REMOVED", blacklistId,
                    "source_debt_id=" + sourceDebtId + "; email=" + safe(toNullableStr(row[1]))
                    + "; license_plate=" + safe(toNullableStr(row[2])));
            return Boolean.TRUE;
        });
    }

    public BlacklistRecord findFinancialByDebt(int sourceDebtId) {
        if (sourceDebtId <= 0) return null;
        Object[] row = nativeSingleRow(BLACKLIST_SELECT.replace("SELECT b.blacklist_id", "SELECT TOP 1 b.blacklist_id")
                + "WHERE b.entry_type = 'FINANCIAL' AND b.source_debt_id = ?", sourceDebtId);
        return row == null ? null : toRecord(row);
    }

    public BlacklistRecord findMatch(String email, String licensePlate) {
        return findMatch(email, licensePlate, null);
    }

    public BlacklistRecord findFinancialMatch(String email, String licensePlate) {
        return findMatch(email, licensePlate, "FINANCIAL");
    }

    private BlacklistRecord findMatch(String email, String licensePlate, String entryType) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        if (normalizedEmail == null && normalizedPlate == null) {
            return null;
        }
        String plateKey = normalizedPlate == null ? null : plateKey(normalizedPlate);
        Object[] row = nativeSingleRow(
                BLACKLIST_SELECT.replace("SELECT b.blacklist_id", "SELECT TOP 1 b.blacklist_id")
                + "WHERE ((? IS NOT NULL AND b.email_normalized = ?) "
                + "OR (? IS NOT NULL AND b.license_plate_normalized = ?)) "
                + "AND (? IS NULL OR b.entry_type = ?) ORDER BY b.blacklist_id",
                normalizedEmail, normalizedEmail, plateKey, plateKey, entryType, entryType);
        return row == null ? null : toRecord(row);
    }

    public boolean isEmailBlacklisted(String email) {
        String normalizedEmail = normalizeEmail(email);
        return normalizedEmail != null && toLong(nativeScalar(
                "SELECT COUNT(1) FROM dbo.Blacklist WHERE email_normalized = ?", normalizedEmail)) > 0L;
    }

    public boolean isLicensePlateBlacklisted(String licensePlate) {
        String normalizedPlate = normalizePlate(licensePlate);
        return normalizedPlate != null && toLong(nativeScalar(
                "SELECT COUNT(1) FROM dbo.Blacklist WHERE license_plate_normalized = ?",
                plateKey(normalizedPlate))) > 0L;
    }

    public boolean isCustomerAccountBlacklisted(Integer customerId, String email) {
        String normalizedEmail = normalizeEmail(email);
        if (customerId == null && normalizedEmail == null) {
            return false;
        }
        return toLong(nativeScalar(
                "SELECT COUNT(1) FROM dbo.Customer c WHERE "
                + "((? IS NOT NULL AND c.customer_id = ?) OR (? IS NOT NULL AND LOWER(LTRIM(RTRIM(c.email))) = ?)) AND ("
                + "EXISTS (SELECT 1 FROM dbo.Blacklist b WHERE b.email_normalized = LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                + "OR EXISTS (SELECT 1 FROM dbo.Vehicle v JOIN dbo.Blacklist b ON b.license_plate_normalized = "
                + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(v.license_plate)), '-', ''), ' ', ''), '.', '')) WHERE v.customer_id = c.customer_id) "
                + "OR EXISTS (SELECT 1 FROM dbo.Monthly_pass mp JOIN dbo.Blacklist b ON b.license_plate_normalized = "
                + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(mp.license_plate)), '-', ''), ' ', ''), '.', '')) WHERE mp.customer_id = c.customer_id))",
                customerId, customerId, normalizedEmail, normalizedEmail)) > 0L;
    }

    public BlacklistRecord findById(int blacklistId) {
        Object[] row = nativeSingleRow(BLACKLIST_SELECT + "WHERE b.blacklist_id = ?", blacklistId);
        return row == null ? null : toRecord(row);
    }

    public List<BlacklistReportRecord> findReports(Integer reporterStaffId) {
        String sql = REPORT_SELECT
                + (reporterStaffId != null ? "WHERE r.reported_by_staff_id = ? " : "")
                + "ORDER BY CASE WHEN r.status = 'PENDING' THEN 0 ELSE 1 END, r.created_at DESC, r.report_id DESC";
        List<Object[]> rows = reporterStaffId != null ? nativeRows(sql, reporterStaffId) : nativeRows(sql);
        List<BlacklistReportRecord> reports = new ArrayList<BlacklistReportRecord>(rows.size());
        for (Object[] row : rows) {
            reports.add(toReportRecord(row));
        }
        return reports;
    }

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

        try {
            int reportId = inTx(em -> {
                if (bookingId != null && toInt(nativeScalar(em, "SELECT COUNT(1) FROM dbo.Booking WHERE booking_id = ?", bookingId)) == 0) {
                    throw new BlacklistException("BOOKING_NOT_FOUND", "The referenced booking was not found.");
                }
                String pk = normalizedPlate == null ? null : plateKey(normalizedPlate);
                if (toLong(nativeScalar(em,
                        "SELECT COUNT(1) FROM dbo.Blacklist_report WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE status = 'PENDING' AND ((? IS NOT NULL AND email_normalized = ?) "
                        + "OR (? IS NOT NULL AND license_plate_normalized = ?))",
                        normalizedEmail, normalizedEmail, pk, pk)) > 0L) {
                    throw new BlacklistException("DUPLICATE_PENDING_REPORT",
                            "A pending report already exists for that email or license plate.");
                }
                int id = toInt(nativeScalar(em,
                        "INSERT INTO dbo.Blacklist_report (customer_name, email, license_plate, reason, "
                        + "evidence_url, booking_id, reported_by_staff_id) OUTPUT INSERTED.report_id VALUES (?, ?, ?, ?, ?, ?, ?)",
                        name, normalizedEmail, normalizedPlate, normalizedReason, normalizedEvidence, bookingId, reporterStaffId));
                recordAudit(em, reporterStaffId, "REPORT", "BLACKLIST_REPORT_CREATED", id,
                        "email=" + safe(normalizedEmail) + "; license_plate=" + safe(normalizedPlate)
                        + "; booking_id=" + (bookingId == null ? "" : bookingId));
                return id;
            });
            return findReportById(reportId);
        } catch (BlacklistException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (isPendingReportUniqueViolation(ex)) {
                throw new BlacklistException("DUPLICATE_PENDING_REPORT",
                        "A pending report already exists for that email or license plate.");
            }
            throw ex;
        }
    }

    public BlacklistReportRecord reviewReport(int reportId, boolean approve, String reviewNote, int reviewerStaffId) {
        String normalizedNote = normalizeOptional(reviewNote);
        if (!approve && normalizedNote == null) {
            throw new BlacklistException("REVIEW_NOTE_REQUIRED", "A rejection reason is required.");
        }
        try {
            inTxVoid(em -> {
                Object[] report = nativeSingleRow(em,
                        "SELECT customer_name, email, license_plate, reason, status "
                        + "FROM dbo.Blacklist_report WITH (UPDLOCK, HOLDLOCK) WHERE report_id = ?", reportId);
                if (report == null) {
                    throw new BlacklistException("REPORT_NOT_FOUND", "Blacklist report was not found.");
                }
                if (!"PENDING".equalsIgnoreCase(toNullableStr(report[4]))) {
                    throw new BlacklistException("REPORT_ALREADY_REVIEWED", "This report has already been reviewed.");
                }

                Integer blacklistId = null;
                if (approve) {
                    String email = normalizeEmail(toNullableStr(report[1]));
                    String plate = normalizePlate(toNullableStr(report[2]));
                    String pk = plate == null ? null : plateKey(plate);
                    blacklistId = toNullableInt(nativeScalar(em,
                            "SELECT TOP 1 blacklist_id FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE (? IS NOT NULL AND email_normalized = ?) "
                            + "OR (? IS NOT NULL AND license_plate_normalized = ?) ORDER BY blacklist_id",
                            email, email, pk, pk));
                    if (blacklistId == null) {
                        blacklistId = toNullableInt(nativeScalar(em,
                                "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, "
                                + "created_by_staff_id, updated_by_staff_id) OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, ?, ?)",
                                toNullableStr(report[0]), email, plate, toNullableStr(report[3]),
                                reviewerStaffId, reviewerStaffId));
                        recordAudit(em, reviewerStaffId, "BLACKLIST", "BLACKLIST_CREATED_FROM_REPORT",
                                blacklistId.intValue(),
                                "report_id=" + reportId + "; email=" + safe(email) + "; license_plate=" + safe(plate));
                    }
                }

                nativeUpdate(em,
                        "UPDATE dbo.Blacklist_report SET status = ?, reviewed_by_staff_id = ?, "
                        + "reviewed_at = SYSDATETIME(), review_note = ?, blacklist_id = ? WHERE report_id = ?",
                        approve ? "APPROVED" : "REJECTED", reviewerStaffId, normalizedNote, blacklistId, reportId);
                recordAudit(em, reviewerStaffId, "REPORT",
                        approve ? "BLACKLIST_REPORT_APPROVED" : "BLACKLIST_REPORT_REJECTED",
                        reportId, "blacklist_id=" + (blacklistId == null ? "" : blacklistId)
                        + "; review_note=" + safe(normalizedNote));
            });
            return findReportById(reportId);
        } catch (BlacklistException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (isUniqueViolation(ex)) {
                throw new BlacklistException("DUPLICATE_IDENTIFIER",
                        "That email or license plate is already on the blacklist.");
            }
            throw ex;
        }
    }

    public BlacklistReportRecord findReportById(int reportId) {
        Object[] row = nativeSingleRow(REPORT_SELECT + "WHERE r.report_id = ?", reportId);
        return row == null ? null : toReportRecord(row);
    }

    private void ensureIdentifiersAvailable(EntityManager em, String email, String plate, Integer excludedId) {
        String pk = plate == null ? null : plateKey(plate);
        String sql = "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE "
                + "((? IS NOT NULL AND email_normalized = ?) OR (? IS NOT NULL AND license_plate_normalized = ?))"
                + (excludedId != null ? " AND blacklist_id <> ?" : "");
        long count = excludedId != null
                ? toLong(nativeScalar(em, sql, email, email, pk, pk, excludedId))
                : toLong(nativeScalar(em, sql, email, email, pk, pk));
        if (count > 0L) {
            throw new BlacklistException("DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    private void recordAudit(EntityManager em, Integer staffId, String kind, String action, int id, String detail) {
        String targetType = "REPORT".equals(kind) ? "BlacklistReport" : "Blacklist";
        nativeUpdate(em,
                "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, ?, ?, ?, SYSDATETIME())",
                staffId, action, targetType, String.valueOf(id), detail);
    }

    private BlacklistRecord toRecord(Object[] row) {
        return new BlacklistRecord(toInt(row[0]), toNullableStr(row[1]), toNullableStr(row[2]), toNullableStr(row[3]),
                toNullableStr(row[4]), toNullableInt(row[5]), toNullableStr(row[6]), toDate(row[7]),
                toNullableInt(row[8]), toNullableStr(row[9]), toDate(row[10]), toNullableStr(row[11]),
                toNullableInt(row[12]));
    }

    private BlacklistReportRecord toReportRecord(Object[] row) {
        return new BlacklistReportRecord(toInt(row[0]), toNullableStr(row[1]), toNullableStr(row[2]), toNullableStr(row[3]),
                toNullableStr(row[4]), toNullableStr(row[5]), toNullableInt(row[6]), toNullableStr(row[7]),
                toNullableInt(row[8]), toNullableStr(row[9]), toDate(row[10]), toNullableInt(row[11]),
                toNullableStr(row[12]), toDate(row[13]), toNullableStr(row[14]), toNullableInt(row[15]));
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
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static boolean isUniqueViolation(RuntimeException exception) {
        return hasMessageToken(exception, "UQ_Blacklist_Email", "UQ_Blacklist_LicensePlate", "2601", "2627");
    }

    private static boolean isPendingReportUniqueViolation(RuntimeException exception) {
        return hasMessageToken(exception, "UQ_BlacklistReport_PendingEmail", "UQ_BlacklistReport_PendingPlate");
    }

    private static boolean hasMessageToken(Throwable t, String... tokens) {
        while (t != null) {
            String msg = t.getMessage();
            if (msg != null) {
                for (String token : tokens) {
                    if (msg.contains(token)) return true;
                }
            }
            t = t.getCause();
        }
        return false;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    @Getter @AllArgsConstructor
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
    }

    @Getter @AllArgsConstructor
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
    }

    @Getter
    public static final class BlacklistException extends RuntimeException {
        private final String code;

        public BlacklistException(String code, String message) {
            super(message);
            this.code = code;
        }
    }
}
