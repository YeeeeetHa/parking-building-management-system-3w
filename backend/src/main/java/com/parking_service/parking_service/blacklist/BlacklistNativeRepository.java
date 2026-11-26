package com.parking_service.parking_service.blacklist;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.parking_service.parking_service.common.validation.InputPatterns;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Repository;

/**
 * PostgreSQL-specific native query repository for {@code blacklist_entry}
 * (plate normalization, {@code FOR UPDATE OF b} row locks, and {@code RETURNING}).
 */
@Repository
public class BlacklistNativeRepository {

    private static final String NORM_PLATE_EXPR =
            "UPPER(REPLACE(REPLACE(REPLACE(BTRIM(%s), '-', ''), ' ', ''), '.', ''))";

    private static final String BLACKLIST_SELECT =
            "SELECT b.blacklist_id, "
            + "COALESCE(NULLIF(c.name, ''), NULLIF(b.subject_name, ''), 'Unknown'), "
            + "COALESCE(NULLIF(c.email, ''), b.subject_email), "
            + "b.subject_plate, "
            + "b.reason, b.reported_by_staff_id, reporter.name, b.created_at, "
            + "b.reviewed_by_staff_id, reviewer.name, b.updated_at, "
            + "b.entry_type, CAST(NULL AS INTEGER) "
            + "FROM blacklist_entry b "
            + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
            + "LEFT JOIN staff reporter ON reporter.staff_id = b.reported_by_staff_id "
            + "LEFT JOIN staff reviewer ON reviewer.staff_id = b.reviewed_by_staff_id ";

    private static final String REPORT_SELECT =
            "SELECT b.blacklist_id, "
            + "COALESCE(NULLIF(c.name, ''), NULLIF(b.subject_name, ''), 'Unknown'), "
            + "COALESCE(NULLIF(c.email, ''), b.subject_email), "
            + "b.subject_plate, "
            + "b.reason, b.evidence_url, "
            + "CASE WHEN b.status = 'PENDING_REVIEW' THEN 'PENDING' WHEN b.status = 'ACTIVE' THEN 'APPROVED' ELSE b.status END, "
            + "b.reported_by_staff_id, reporter.name, b.created_at, "
            + "b.reviewed_by_staff_id, reviewer.name, b.reviewed_at, "
            + "b.review_note, CASE WHEN b.status = 'ACTIVE' THEN b.blacklist_id ELSE NULL END "
            + "FROM blacklist_entry b "
            + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
            + "LEFT JOIN staff reporter ON reporter.staff_id = b.reported_by_staff_id "
            + "LEFT JOIN staff reviewer ON reviewer.staff_id = b.reviewed_by_staff_id ";

    @PersistenceContext
    private EntityManager em;

    public List<BlacklistRecord> findAllActive() {
        List<Object[]> rows = nativeRows(BLACKLIST_SELECT
                + "WHERE b.status = 'ACTIVE' ORDER BY b.updated_at DESC, b.blacklist_id DESC");
        return rows.stream().map(this::toRecord).toList();
    }

    public BlacklistRecord findById(int blacklistId) {
        Object[] row = nativeSingleRow(BLACKLIST_SELECT + "WHERE b.blacklist_id = ?1", blacklistId);
        return row == null ? null : toRecord(row);
    }

    public BlacklistRecord findMatch(String email, String licensePlate) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedPlate = normalizePlate(licensePlate);
        if (normalizedEmail == null && normalizedPlate == null) {
            return null;
        }
        String plateKey = normalizedPlate == null ? null : InputPatterns.normalizePlateKey(normalizedPlate);
        Object[] row = nativeSingleRow(
                BLACKLIST_SELECT
                + "WHERE b.status = 'ACTIVE' AND ("
                + "  (CAST(?1 AS VARCHAR) IS NOT NULL AND (LOWER(BTRIM(COALESCE(b.subject_email, ''))) = CAST(?2 AS VARCHAR) "
                + "    OR LOWER(BTRIM(COALESCE(c.email, ''))) = CAST(?3 AS VARCHAR))) "
                + "  OR (CAST(?4 AS VARCHAR) IS NOT NULL AND "
                + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, '')") + " = CAST(?5 AS VARCHAR))"
                + ") ORDER BY b.blacklist_id LIMIT 1",
                normalizedEmail, normalizedEmail, normalizedEmail, plateKey, plateKey);
        return row == null ? null : toRecord(row);
    }

    public long countActiveIdentifierConflicts(String normalizedEmail, String plateKey, Integer excludedId) {
        String sql = "SELECT COUNT(1) FROM blacklist_entry b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "WHERE b.status = 'ACTIVE' AND ("
                + "  (CAST(?1 AS VARCHAR) IS NOT NULL AND LOWER(BTRIM(COALESCE(b.subject_email, c.email, ''))) = CAST(?2 AS VARCHAR)) "
                + "  OR (CAST(?3 AS VARCHAR) IS NOT NULL AND "
                + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, '')") + " = CAST(?4 AS VARCHAR))"
                + ")"
                + (excludedId != null ? " AND b.blacklist_id <> ?5" : "");
        Object scalar = excludedId != null
                ? nativeScalar(sql, normalizedEmail, normalizedEmail, plateKey, plateKey, excludedId)
                : nativeScalar(sql, normalizedEmail, normalizedEmail, plateKey, plateKey);
        return toLong(scalar);
    }

    public boolean existsById(int blacklistId) {
        return toLong(nativeScalar("SELECT COUNT(1) FROM blacklist_entry WHERE blacklist_id = ?1", blacklistId)) > 0L;
    }

    public Integer resolveCustomerIdByEmail(String normalizedEmail) {
        if (normalizedEmail == null) {
            return null;
        }
        return toNullableInt(nativeScalar(
                "SELECT customer_id FROM customer WHERE LOWER(BTRIM(email)) = ?1 LIMIT 1", normalizedEmail));
    }

    public int insertManualActive(
            Integer customerId,
            String name,
            String normalizedEmail,
            String normalizedPlate,
            String reason,
            int staffId) {
        Object id = nativeScalar(
                "INSERT INTO blacklist_entry "
                + "(entry_type, status, customer_id, subject_name, subject_email, subject_plate, "
                + "reason, reported_by_staff_id, reviewed_by_staff_id, reviewed_at) "
                + "VALUES ('MANUAL', 'ACTIVE', ?1, ?2, ?3, ?4, ?5, ?6, ?7, LOCALTIMESTAMP(0)) "
                + "RETURNING blacklist_id",
                customerId, name, normalizedEmail, normalizedPlate, reason, staffId, staffId);
        return toInt(id);
    }

    public void updateEntry(
            int blacklistId,
            Integer customerId,
            String name,
            String normalizedEmail,
            String normalizedPlate,
            String reason,
            int staffId) {
        nativeUpdate(
                "UPDATE blacklist_entry SET customer_id = ?1, "
                + "subject_name = ?2, subject_email = ?3, subject_plate = ?4, reason = ?5, "
                + "reviewed_by_staff_id = ?6, reviewed_at = LOCALTIMESTAMP(0), updated_at = LOCALTIMESTAMP(0) "
                + "WHERE blacklist_id = ?7",
                customerId, name, normalizedEmail, normalizedPlate, reason, staffId, blacklistId);
    }

    public Object[] lockForDelete(int blacklistId) {
        return nativeSingleRow(
                "SELECT COALESCE(c.email, b.subject_email), b.subject_plate "
                + "FROM blacklist_entry b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "WHERE b.blacklist_id = ?1 FOR UPDATE OF b",
                blacklistId);
    }

    public void deleteByIdNative(int blacklistId) {
        nativeUpdate("DELETE FROM blacklist_entry WHERE blacklist_id = ?1", blacklistId);
    }

    public List<BlacklistReportRecord> findReports(Integer reporterStaffId) {
        String sql = REPORT_SELECT
                + "WHERE b.entry_type = 'REPORTED' "
                + (reporterStaffId != null ? "AND b.reported_by_staff_id = ?1 " : "")
                + "ORDER BY CASE WHEN b.status = 'PENDING_REVIEW' THEN 0 ELSE 1 END, b.created_at DESC, b.blacklist_id DESC";
        List<Object[]> rows = reporterStaffId != null ? nativeRows(sql, reporterStaffId) : nativeRows(sql);
        return rows.stream().map(this::toReportRecord).toList();
    }

    public BlacklistReportRecord findReportById(int reportId) {
        Object[] row = nativeSingleRow(REPORT_SELECT + "WHERE b.blacklist_id = ?1", reportId);
        return row == null ? null : toReportRecord(row);
    }

    public long countPendingReportsForIdentifiers(String normalizedEmail, String plateKey) {
        Object scalar = nativeScalar(
                "SELECT COUNT(1) FROM blacklist_entry b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "WHERE b.entry_type = 'REPORTED' AND b.status = 'PENDING_REVIEW' "
                + "AND ((CAST(?1 AS VARCHAR) IS NOT NULL AND LOWER(BTRIM(COALESCE(b.subject_email, c.email, ''))) = CAST(?2 AS VARCHAR)) "
                + "OR (CAST(?3 AS VARCHAR) IS NOT NULL AND "
                + String.format(NORM_PLATE_EXPR, "COALESCE(b.subject_plate, '')") + " = CAST(?4 AS VARCHAR)))",
                normalizedEmail, normalizedEmail, plateKey, plateKey);
        return toLong(scalar);
    }

    public int insertReportedPending(
            Integer customerId,
            String name,
            String normalizedEmail,
            String normalizedPlate,
            String reason,
            String evidenceUrl,
            int reporterStaffId) {
        Object id = nativeScalar(
                "INSERT INTO blacklist_entry "
                + "(entry_type, status, customer_id, subject_name, subject_email, subject_plate, "
                + "reason, evidence_url, reported_by_staff_id) "
                + "VALUES ('REPORTED', 'PENDING_REVIEW', ?1, ?2, ?3, ?4, ?5, ?6, ?7) "
                + "RETURNING blacklist_id",
                customerId, name, normalizedEmail, normalizedPlate, reason, evidenceUrl, reporterStaffId);
        return toInt(id);
    }

    public Object[] lockReportForReview(int reportId) {
        return nativeSingleRow(
                "SELECT COALESCE(c.name, b.subject_name), COALESCE(c.email, b.subject_email), "
                + "b.subject_plate, b.reason, b.status "
                + "FROM blacklist_entry b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "WHERE b.blacklist_id = ?1 FOR UPDATE OF b",
                reportId);
    }

    public void updateReportReview(int reportId, String status, int reviewerStaffId, String reviewNote) {
        nativeUpdate(
                "UPDATE blacklist_entry SET status = ?1, reviewed_by_staff_id = ?2, "
                + "reviewed_at = LOCALTIMESTAMP(0), updated_at = LOCALTIMESTAMP(0), review_note = ?3 "
                + "WHERE blacklist_id = ?4",
                status, reviewerStaffId, reviewNote, reportId);
    }

    private Object nativeScalar(String sql, Object... params) {
        Query q = bind(em.createNativeQuery(sql), params);
        List<?> result = q.getResultList();
        return result.isEmpty() ? null : result.get(0);
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> nativeRows(String sql, Object... params) {
        return bind(em.createNativeQuery(sql), params).getResultList();
    }

    private Object[] nativeSingleRow(String sql, Object... params) {
        List<Object[]> rows = nativeRows(sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void nativeUpdate(String sql, Object... params) {
        bind(em.createNativeQuery(sql), params).executeUpdate();
    }

    private Query bind(Query query, Object... params) {
        for (int i = 0; i < params.length; i++) {
            query.setParameter(i + 1, params[i]);
        }
        return query;
    }

    private BlacklistRecord toRecord(Object[] row) {
        return new BlacklistRecord(
                toInt(row[0]),
                toNullableStr(row[1]),
                toNullableStr(row[2]),
                toNullableStr(row[3]),
                toNullableStr(row[4]),
                toNullableInt(row[5]),
                toNullableStr(row[6]),
                toLocalDateTime(row[7]),
                toNullableInt(row[8]),
                toNullableStr(row[9]),
                toLocalDateTime(row[10]),
                toNullableStr(row[11]),
                toNullableInt(row[12]));
    }

    private BlacklistReportRecord toReportRecord(Object[] row) {
        return new BlacklistReportRecord(
                toInt(row[0]),
                toNullableStr(row[1]),
                toNullableStr(row[2]),
                toNullableStr(row[3]),
                toNullableStr(row[4]),
                toNullableStr(row[5]),
                toNullableStr(row[6]),
                toNullableInt(row[7]),
                toNullableStr(row[8]),
                toLocalDateTime(row[9]),
                toNullableInt(row[10]),
                toNullableStr(row[11]),
                toLocalDateTime(row[12]),
                toNullableStr(row[13]),
                toNullableInt(row[14]));
    }

    public static String normalizeEmail(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizePlate(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static int toInt(Object val) {
        return val instanceof Number n ? n.intValue() : 0;
    }

    private static long toLong(Object val) {
        return val instanceof Number n ? n.longValue() : 0L;
    }

    private static Integer toNullableInt(Object val) {
        return val instanceof Number n ? n.intValue() : null;
    }

    private static String toNullableStr(Object val) {
        return val == null ? null : String.valueOf(val);
    }

    private static LocalDateTime toLocalDateTime(Object val) {
        if (val instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (val instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return null;
    }

    public record BlacklistRecord(
            int blacklistId,
            String customerName,
            String email,
            String licensePlate,
            String reason,
            Integer createdByStaffId,
            String createdByName,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
            Integer updatedByStaffId,
            String updatedByName,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime updatedAt,
            String entryType,
            Integer sourceDebtId) {
    }

    public record BlacklistReportRecord(
            int reportId,
            String customerName,
            String email,
            String licensePlate,
            String reason,
            String evidenceUrl,
            String status,
            Integer reportedByStaffId,
            String reportedByName,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
            Integer reviewedByStaffId,
            String reviewedByName,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime reviewedAt,
            String reviewNote,
            Integer blacklistId) {
    }
}
