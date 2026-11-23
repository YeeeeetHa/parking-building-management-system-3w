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
 * Data access and matching rules for customers blocked from parking services ({@code blacklist_entry}).
 */
public class BlacklistJpaController extends BaseJpaDao<Object, Integer> {

    private static final String NORM_PLATE_EXPR =
            "UPPER(REPLACE(REPLACE(REPLACE(BTRIM(%s), '-', ''), ' ', ''), '.', ''))";

    private static final String BLACKLIST_SELECT =
            "SELECT b.blacklist_id, "
            + "COALESCE(NULLIF(c.name, ''), NULLIF(b.subject_name, ''), 'Unknown'), "
            + "COALESCE(NULLIF(c.email, ''), b.subject_email), "
            + "COALESCE(NULLIF(v.license_plate, ''), b.subject_plate), "
            + "b.reason, b.reported_by_staff_id, reporter.name, b.created_at, "
            + "b.reviewed_by_staff_id, reviewer.name, b.updated_at, "
            + "b.entry_type, b.source_debt_id "
            + "FROM blacklist_entry b "
            + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
            + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
            + "LEFT JOIN staff reporter ON reporter.staff_id = b.reported_by_staff_id "
            + "LEFT JOIN staff reviewer ON reviewer.staff_id = b.reviewed_by_staff_id ";

    private static final String REPORT_SELECT =
            "SELECT b.blacklist_id, "
            + "COALESCE(NULLIF(c.name, ''), NULLIF(b.subject_name, ''), 'Unknown'), "
            + "COALESCE(NULLIF(c.email, ''), b.subject_email), "
            + "COALESCE(NULLIF(v.license_plate, ''), b.subject_plate), "
            + "b.reason, b.evidence_url, b.booking_id, "
            + "CASE WHEN b.status = 'PENDING_REVIEW' THEN 'PENDING' WHEN b.status = 'ACTIVE' THEN 'APPROVED' ELSE b.status END, "
            + "b.reported_by_staff_id, reporter.name, b.created_at, "
            + "b.reviewed_by_staff_id, reviewer.name, b.reviewed_at, "
            + "b.review_note, CASE WHEN b.status = 'ACTIVE' THEN b.blacklist_id ELSE NULL END "
            + "FROM blacklist_entry b "
            + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
            + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
            + "LEFT JOIN staff reporter ON reporter.staff_id = b.reported_by_staff_id "
            + "LEFT JOIN staff reviewer ON reviewer.staff_id = b.reviewed_by_staff_id ";

    public BlacklistJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public List<BlacklistRecord> findAll() {
        List<Object[]> rows = nativeRows(BLACKLIST_SELECT
                + "WHERE b.status = 'ACTIVE' ORDER BY b.updated_at DESC, b.blacklist_id DESC");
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
        if (normalizedReason == null) {
            normalizedReason = "Manual blacklist entry";
        }
        requireIdentifier(normalizedEmail, normalizedPlate);

        try {
            final String reasonFinal = normalizedReason;
            int id = inTx(em -> {
                ensureIdentifiersAvailable(em, normalizedEmail, normalizedPlate, null);
                Integer customerId = resolveCustomerId(em, normalizedEmail);
                Integer vehicleId = resolveVehicleId(em, normalizedPlate);
                int createdId = toInt(nativeScalar(em,
                        "INSERT INTO blacklist_entry "
                        + "(entry_type, status, customer_id, vehicle_id, subject_name, subject_email, subject_plate, "
                        + "reason, reported_by_staff_id, reviewed_by_staff_id, reviewed_at) "
                        + "VALUES ('MANUAL', 'ACTIVE', ?, ?, ?, ?, ?, ?, ?, ?, LOCALTIMESTAMP(0)) "
                        + "RETURNING blacklist_id",
                        customerId, vehicleId, name, normalizedEmail, normalizedPlate, reasonFinal, staffId, staffId));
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
        if (normalizedReason == null) {
            normalizedReason = "Manual blacklist entry";
        }
        requireIdentifier(normalizedEmail, normalizedPlate);

        try {
            final String reasonFinal = normalizedReason;
            inTxVoid(em -> {
                if (toInt(nativeScalar(em,
                        "SELECT COUNT(1) FROM blacklist_entry WHERE blacklist_id = ?",
                        blacklistId)) == 0) {
                    throw new BlacklistException("NOT_FOUND", "Blacklist entry was not found.");
                }
                ensureIdentifiersAvailable(em, normalizedEmail, normalizedPlate, Integer.valueOf(blacklistId));
                Integer customerId = resolveCustomerId(em, normalizedEmail);
                Integer vehicleId = resolveVehicleId(em, normalizedPlate);
                nativeUpdate(em,
                        "UPDATE blacklist_entry SET customer_id = ?, vehicle_id = ?, "
                        + "subject_name = ?, subject_email = ?, subject_plate = ?, reason = ?, "
                        + "reviewed_by_staff_id = ?, reviewed_at = LOCALTIMESTAMP(0), updated_at = LOCALTIMESTAMP(0) "
                        + "WHERE blacklist_id = ?",
                        customerId, vehicleId, name, normalizedEmail, normalizedPlate, reasonFinal, staffId, blacklistId);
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
                    "SELECT COALESCE(c.email, b.subject_email), COALESCE(v.license_plate, b.subject_plate) "
                    + "FROM blacklist_entry b "
                    + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                    + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                    + "WHERE b.blacklist_id = ? FOR UPDATE OF b",
                    blacklistId);
            if (identifiers == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            nativeUpdate(em, "DELETE FROM blacklist_entry WHERE blacklist_id = ?", blacklistId);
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
        if (normalizedReason == null) {
            normalizedReason = "Unpaid overstay debt";
        }
        requireIdentifier(normalizedEmail, normalizedPlate);
        if (sourceDebtId <= 0) {
            throw new BlacklistException("INVALID_DEBT_ID", "A valid overstay debt is required.");
        }

        try {
            final String reasonFinal = normalizedReason;
            int blacklistId = inTx(em -> {
                Integer existingId = toNullableInt(nativeScalar(em,
                        "SELECT blacklist_id FROM blacklist_entry "
                        + "WHERE entry_type = 'FINANCIAL' AND source_debt_id = ? LIMIT 1",
                        sourceDebtId));
                if (existingId != null) {
                    return existingId.intValue();
                }
                Object[] debtRow = nativeSingleRow(em,
                        "SELECT od.booking_id, COALESCE(b.customer_id, tv.customer_id), COALESCE(b.vehicle_id, t.vehicle_id) "
                        + "FROM overstay_debt od "
                        + "LEFT JOIN booking b ON b.booking_id = od.booking_id "
                        + "LEFT JOIN ticket t ON t.ticket_id = od.ticket_id "
                        + "LEFT JOIN vehicle tv ON tv.vehicle_id = t.vehicle_id "
                        + "WHERE od.overstay_debt_id = ? AND od.status IN ('PENDING', 'BLACKLISTED') FOR UPDATE OF od",
                        sourceDebtId);
                if (debtRow == null) {
                    throw new BlacklistException("DEBT_NOT_PAYABLE",
                            "The overstay debt does not exist or is no longer payable.");
                }
                Integer bookingId = toNullableInt(debtRow[0]);
                Integer customerId = toNullableInt(debtRow[1]);
                if (customerId == null) customerId = resolveCustomerId(em, normalizedEmail);
                Integer vehicleId = toNullableInt(debtRow[2]);
                if (vehicleId == null) vehicleId = resolveVehicleId(em, normalizedPlate);

                int createdId = toInt(nativeScalar(em,
                        "INSERT INTO blacklist_entry "
                        + "(entry_type, status, customer_id, vehicle_id, source_debt_id, booking_id, "
                        + "subject_name, subject_email, subject_plate, reason) "
                        + "VALUES ('FINANCIAL', 'ACTIVE', ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "RETURNING blacklist_id",
                        customerId, vehicleId, sourceDebtId, bookingId,
                        name, normalizedEmail, normalizedPlate, reasonFinal));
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
                    "SELECT b.blacklist_id, COALESCE(c.email, b.subject_email), COALESCE(v.license_plate, b.subject_plate) "
                    + "FROM blacklist_entry b "
                    + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                    + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                    + "WHERE b.entry_type = 'FINANCIAL' AND b.source_debt_id = ? LIMIT 1",
                    sourceDebtId);
            if (row == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            int blacklistId = toInt(row[0]);
            if (nativeUpdate(em, "DELETE FROM blacklist_entry WHERE blacklist_id = ? "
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
        Object[] row = nativeSingleRow(BLACKLIST_SELECT
                + "WHERE b.entry_type = 'FINANCIAL' AND b.source_debt_id = ? LIMIT 1", sourceDebtId);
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
                BLACKLIST_SELECT
                + "WHERE b.status = 'ACTIVE' AND ("
                + "  (CAST(? AS VARCHAR) IS NOT NULL AND (LOWER(BTRIM(COALESCE(b.subject_email, ''))) = CAST(? AS VARCHAR) "
                + "    OR LOWER(BTRIM(COALESCE(c.email, ''))) = CAST(? AS VARCHAR))) "
                + "  OR (CAST(? AS VARCHAR) IS NOT NULL AND ("
                + "    " + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, '')") + " = CAST(? AS VARCHAR) "
                + "    OR " + String.format(NORM_PLATE_EXPR, "COALESCE(v.license_plate, '')") + " = CAST(? AS VARCHAR)))"
                + ") AND (CAST(? AS VARCHAR) IS NULL OR b.entry_type = CAST(? AS VARCHAR)) "
                + "ORDER BY b.blacklist_id LIMIT 1",
                normalizedEmail, normalizedEmail, normalizedEmail,
                plateKey, plateKey, plateKey,
                entryType, entryType);
        return row == null ? null : toRecord(row);
    }

    public boolean isEmailBlacklisted(String email) {
        String normalizedEmail = normalizeEmail(email);
        return normalizedEmail != null && toLong(nativeScalar(
                "SELECT COUNT(1) FROM blacklist_entry b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "WHERE b.status = 'ACTIVE' AND (LOWER(BTRIM(COALESCE(b.subject_email, ''))) = ? "
                + "OR LOWER(BTRIM(COALESCE(c.email, ''))) = ?)",
                normalizedEmail, normalizedEmail)) > 0L;
    }

    public boolean isLicensePlateBlacklisted(String licensePlate) {
        String normalizedPlate = normalizePlate(licensePlate);
        if (normalizedPlate == null) return false;
        String pk = plateKey(normalizedPlate);
        return toLong(nativeScalar(
                "SELECT COUNT(1) FROM blacklist_entry b "
                + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                + "WHERE b.status = 'ACTIVE' AND ("
                + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, '')") + " = ? OR "
                + String.format(NORM_PLATE_EXPR, "COALESCE(v.license_plate, '')") + " = ?)",
                pk, pk)) > 0L;
    }

    public boolean isCustomerAccountBlacklisted(Integer customerId, String email) {
        String normalizedEmail = normalizeEmail(email);
        if (customerId == null && normalizedEmail == null) {
            return false;
        }
        return toLong(nativeScalar(
                "SELECT COUNT(1) FROM customer c WHERE "
                + "((CAST(? AS INTEGER) IS NOT NULL AND c.customer_id = CAST(? AS INTEGER)) "
                + "OR (CAST(? AS VARCHAR) IS NOT NULL AND LOWER(BTRIM(c.email)) = CAST(? AS VARCHAR))) AND ("
                + "EXISTS (SELECT 1 FROM blacklist_entry b LEFT JOIN customer bc ON bc.customer_id = b.customer_id "
                + "  WHERE b.status = 'ACTIVE' AND (b.customer_id = c.customer_id "
                + "    OR LOWER(NULLIF(BTRIM(COALESCE(b.subject_email, bc.email, '')), '')) = LOWER(NULLIF(BTRIM(c.email), '')))) "
                + "OR EXISTS (SELECT 1 FROM vehicle v JOIN blacklist_entry b ON b.status = 'ACTIVE' "
                + "  LEFT JOIN vehicle bv ON bv.vehicle_id = b.vehicle_id "
                + "  WHERE v.customer_id = c.customer_id AND (b.vehicle_id = v.vehicle_id "
                + "    OR " + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, bv.license_plate, '')")
                + "       = " + String.format(NORM_PLATE_EXPR, "v.license_plate") + ")) "
                + "OR EXISTS (SELECT 1 FROM monthly_pass mp JOIN vehicle v ON v.vehicle_id = mp.vehicle_id "
                + "  JOIN blacklist_entry b ON b.status = 'ACTIVE' "
                + "  LEFT JOIN vehicle bv ON bv.vehicle_id = b.vehicle_id "
                + "  WHERE mp.customer_id = c.customer_id AND (b.vehicle_id = v.vehicle_id "
                + "    OR " + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, bv.license_plate, '')")
                + "       = " + String.format(NORM_PLATE_EXPR, "v.license_plate") + ")))",
                customerId, customerId, normalizedEmail, normalizedEmail)) > 0L;
    }

    public BlacklistRecord findById(int blacklistId) {
        Object[] row = nativeSingleRow(BLACKLIST_SELECT + "WHERE b.blacklist_id = ?", blacklistId);
        return row == null ? null : toRecord(row);
    }

    public List<BlacklistReportRecord> findReports(Integer reporterStaffId) {
        String sql = REPORT_SELECT
                + "WHERE b.entry_type = 'REPORTED' "
                + (reporterStaffId != null ? "AND b.reported_by_staff_id = ? " : "")
                + "ORDER BY CASE WHEN b.status = 'PENDING_REVIEW' THEN 0 ELSE 1 END, b.created_at DESC, b.blacklist_id DESC";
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
                if (bookingId != null && toInt(nativeScalar(em, "SELECT COUNT(1) FROM booking WHERE booking_id = ?", bookingId)) == 0) {
                    throw new BlacklistException("BOOKING_NOT_FOUND", "The referenced booking was not found.");
                }
                String pk = normalizedPlate == null ? null : plateKey(normalizedPlate);
                if (toLong(nativeScalar(em,
                        "SELECT COUNT(1) FROM blacklist_entry b "
                        + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                        + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                        + "WHERE b.entry_type = 'REPORTED' AND b.status = 'PENDING_REVIEW' "
                        + "AND ((CAST(? AS VARCHAR) IS NOT NULL AND LOWER(BTRIM(COALESCE(b.subject_email, c.email, ''))) = CAST(? AS VARCHAR)) "
                        + "OR (CAST(? AS VARCHAR) IS NOT NULL AND " + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, v.license_plate, '')") + " = CAST(? AS VARCHAR)))",
                        normalizedEmail, normalizedEmail, pk, pk)) > 0L) {
                    throw new BlacklistException("DUPLICATE_PENDING_REPORT",
                            "A pending report already exists for that email or license plate.");
                }
                Integer customerId = resolveCustomerId(em, normalizedEmail);
                Integer vehicleId = resolveVehicleId(em, normalizedPlate);
                int id = toInt(nativeScalar(em,
                        "INSERT INTO blacklist_entry "
                        + "(entry_type, status, customer_id, vehicle_id, booking_id, "
                        + "subject_name, subject_email, subject_plate, reason, evidence_url, reported_by_staff_id) "
                        + "VALUES ('REPORTED', 'PENDING_REVIEW', ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "RETURNING blacklist_id",
                        customerId, vehicleId, bookingId,
                        name, normalizedEmail, normalizedPlate, normalizedReason, normalizedEvidence, reporterStaffId));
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
                        "SELECT COALESCE(c.name, b.subject_name), COALESCE(c.email, b.subject_email), "
                        + "COALESCE(v.license_plate, b.subject_plate), b.reason, b.status "
                        + "FROM blacklist_entry b "
                        + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                        + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                        + "WHERE b.blacklist_id = ? FOR UPDATE OF b", reportId);
                if (report == null) {
                    throw new BlacklistException("REPORT_NOT_FOUND", "Blacklist report was not found.");
                }
                if (!"PENDING_REVIEW".equalsIgnoreCase(toNullableStr(report[4]))) {
                    throw new BlacklistException("REPORT_ALREADY_REVIEWED", "This report has already been reviewed.");
                }

                String email = normalizeEmail(toNullableStr(report[1]));
                String plate = normalizePlate(toNullableStr(report[2]));
                if (approve) {
                    ensureIdentifiersAvailable(em, email, plate, Integer.valueOf(reportId));
                }

                nativeUpdate(em,
                        "UPDATE blacklist_entry SET status = ?, reviewed_by_staff_id = ?, "
                        + "reviewed_at = LOCALTIMESTAMP(0), updated_at = LOCALTIMESTAMP(0), review_note = ? "
                        + "WHERE blacklist_id = ?",
                        approve ? "ACTIVE" : "REJECTED", reviewerStaffId, normalizedNote, reportId);
                recordAudit(em, reviewerStaffId, "REPORT",
                        approve ? "BLACKLIST_REPORT_APPROVED" : "BLACKLIST_REPORT_REJECTED",
                        reportId, "blacklist_id=" + (approve ? reportId : "")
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
        Object[] row = nativeSingleRow(REPORT_SELECT + "WHERE b.blacklist_id = ?", reportId);
        return row == null ? null : toReportRecord(row);
    }

    private void ensureIdentifiersAvailable(EntityManager em, String email, String plate, Integer excludedId) {
        String pk = plate == null ? null : plateKey(plate);
        String sql = "SELECT COUNT(1) FROM blacklist_entry b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                + "WHERE b.status = 'ACTIVE' AND ("
                + "  (CAST(? AS VARCHAR) IS NOT NULL AND LOWER(BTRIM(COALESCE(b.subject_email, c.email, ''))) = CAST(? AS VARCHAR)) "
                + "  OR (CAST(? AS VARCHAR) IS NOT NULL AND " + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, v.license_plate, '')") + " = CAST(? AS VARCHAR))"
                + ")"
                + (excludedId != null ? " AND b.blacklist_id <> ?" : "");
        long count = excludedId != null
                ? toLong(nativeScalar(em, sql, email, email, pk, pk, excludedId))
                : toLong(nativeScalar(em, sql, email, email, pk, pk));
        if (count > 0L) {
            throw new BlacklistException("DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    private Integer resolveCustomerId(EntityManager em, String normalizedEmail) {
        if (normalizedEmail == null) return null;
        return toNullableInt(nativeScalar(em,
                "SELECT customer_id FROM customer WHERE LOWER(BTRIM(email)) = ? LIMIT 1", normalizedEmail));
    }

    private Integer resolveVehicleId(EntityManager em, String normalizedPlate) {
        if (normalizedPlate == null) return null;
        return toNullableInt(nativeScalar(em,
                "SELECT vehicle_id FROM vehicle WHERE " + String.format(NORM_PLATE_EXPR, "license_plate") + " = ? LIMIT 1",
                plateKey(normalizedPlate)));
    }

    private void recordAudit(EntityManager em, Integer staffId, String kind, String action, int id, String detail) {
        String targetType = "REPORT".equals(kind) ? "BlacklistReport" : "Blacklist";
        nativeUpdate(em,
                "INSERT INTO audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, ?, ?, ?, LOCALTIMESTAMP(0))",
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
        return hasMessageToken(exception, "uq_bl_", "23505", "duplicate key");
    }

    private static boolean isPendingReportUniqueViolation(RuntimeException exception) {
        return hasMessageToken(exception, "uq_bl_", "23505");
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
