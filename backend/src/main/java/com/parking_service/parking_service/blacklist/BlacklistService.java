package com.parking_service.parking_service.blacklist;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistRecord;
import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistReportRecord;
import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business rules for active blacklist entries, violation reports, and public checks.
 */
@Service
@RequiredArgsConstructor
public class BlacklistService {

    private final BlacklistNativeRepository blacklistNativeRepository;
    private final AuditLogService auditLogService;
    private final AppProperties appProperties;

    @Transactional(readOnly = true)
    public List<BlacklistRecord> findAllActive() {
        return blacklistNativeRepository.findAllActive();
    }

    @Transactional(readOnly = true)
    public List<BlacklistReportRecord> findReports(Integer reporterStaffId) {
        return blacklistNativeRepository.findReports(reporterStaffId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> publicCheck(String emailRaw, String plateRaw) {
        String email = trimToNull(emailRaw);
        String plate = trimToNull(plateRaw);
        if (email == null && plate == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter an email address or license plate to check.");
        }
        if (email != null && (email.length() > 255 || !InputPatterns.isValidEmail(email))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid email address.");
        }
        if (plate != null && plate.length() > 20) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid license plate.");
        }

        BlacklistRecord emailMatch = email == null ? null : blacklistNativeRepository.findMatch(email, null);
        BlacklistRecord plateMatch = plate == null ? null : blacklistNativeRepository.findMatch(null, plate);
        return ApiResponses.ok(
                "emailBlacklisted", emailMatch != null,
                "licensePlateBlacklisted", plateMatch != null,
                "emailDetails", detailsMap(emailMatch),
                "licensePlateDetails", detailsMap(plateMatch));
    }

    @Transactional
    public BlacklistRecord createManual(
            String customerName,
            String email,
            String licensePlate,
            String reason,
            int staffId) {
        validateEntryFields(customerName, email, licensePlate, reason, false, null);
        String name = customerName.trim();
        String normEmail = BlacklistNativeRepository.normalizeEmail(email);
        String normPlate = BlacklistNativeRepository.normalizePlate(licensePlate);
        String normReason = trimToNull(reason);
        if (normReason == null) {
            normReason = "Manual blacklist entry";
        }
        ensureIdentifiersAvailable(normEmail, normPlate, null);

        try {
            Integer customerId = blacklistNativeRepository.resolveCustomerIdByEmail(normEmail);
            int createdId = blacklistNativeRepository.insertManualActive(
                    customerId, name, normEmail, normPlate, normReason, staffId);
            auditLogService.record(
                    staffId,
                    "BLACKLIST_CREATED",
                    "Blacklist",
                    String.valueOf(createdId),
                    "email=" + safe(normEmail) + "; license_plate=" + safe(normPlate));
            return blacklistNativeRepository.findById(createdId);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    @Transactional
    public BlacklistRecord updateManual(
            int blacklistId,
            String customerName,
            String email,
            String licensePlate,
            String reason,
            int staffId) {
        validateEntryFields(customerName, email, licensePlate, reason, false, null);
        String name = customerName.trim();
        String normEmail = BlacklistNativeRepository.normalizeEmail(email);
        String normPlate = BlacklistNativeRepository.normalizePlate(licensePlate);
        String normReason = trimToNull(reason);
        if (normReason == null) {
            normReason = "Manual blacklist entry";
        }
        if (!blacklistNativeRepository.existsById(blacklistId)) {
            throw ApiException.withErrorCode(HttpStatus.NOT_FOUND, "NOT_FOUND", "Blacklist entry was not found.");
        }
        ensureIdentifiersAvailable(normEmail, normPlate, blacklistId);

        try {
            Integer customerId = blacklistNativeRepository.resolveCustomerIdByEmail(normEmail);
            blacklistNativeRepository.updateEntry(
                    blacklistId, customerId, name, normEmail, normPlate, normReason, staffId);
            auditLogService.record(
                    staffId,
                    "BLACKLIST_UPDATED",
                    "Blacklist",
                    String.valueOf(blacklistId),
                    "email=" + safe(normEmail) + "; license_plate=" + safe(normPlate));
            return blacklistNativeRepository.findById(blacklistId);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    @Transactional
    public void deleteEntry(int blacklistId, int staffId) {
        Object[] identifiers = blacklistNativeRepository.lockForDelete(blacklistId);
        if (identifiers == null) {
            throw ApiException.withErrorCode(HttpStatus.NOT_FOUND, "NOT_FOUND", "Blacklist entry was not found.");
        }
        blacklistNativeRepository.deleteByIdNative(blacklistId);
        String emailVal = identifiers[0] == null ? "" : String.valueOf(identifiers[0]);
        String plateVal = identifiers[1] == null ? "" : String.valueOf(identifiers[1]);
        auditLogService.record(
                staffId,
                "BLACKLIST_REMOVED",
                "Blacklist",
                String.valueOf(blacklistId),
                "email=" + emailVal + "; license_plate=" + plateVal);
    }

    @Transactional
    public BlacklistReportRecord createReport(
            String customerName,
            String email,
            String licensePlate,
            String reason,
            String evidenceUrl,
            int reporterStaffId) {
        validateEntryFields(customerName, email, licensePlate, reason, true, evidenceUrl);
        String name = customerName.trim();
        String normEmail = BlacklistNativeRepository.normalizeEmail(email);
        String normPlate = BlacklistNativeRepository.normalizePlate(licensePlate);
        String normReason = trimToNull(reason);
        String normEvidence = trimToNull(evidenceUrl);
        String plateKey = normPlate == null ? null : InputPatterns.normalizePlateKey(normPlate);

        if (blacklistNativeRepository.countPendingReportsForIdentifiers(normEmail, plateKey) > 0L) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_PENDING_REPORT",
                    "A pending report already exists for that email or license plate.");
        }

        try {
            Integer customerId = blacklistNativeRepository.resolveCustomerIdByEmail(normEmail);
            int reportId = blacklistNativeRepository.insertReportedPending(
                    customerId, name, normEmail, normPlate, normReason, normEvidence, reporterStaffId);
            auditLogService.record(
                    reporterStaffId,
                    "BLACKLIST_REPORT_CREATED",
                    "BlacklistReport",
                    String.valueOf(reportId),
                    "email=" + safe(normEmail) + "; license_plate=" + safe(normPlate));
            return blacklistNativeRepository.findReportById(reportId);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_PENDING_REPORT",
                    "A pending report already exists for that email or license plate.");
        }
    }

    @Transactional
    public BlacklistReportRecord reviewReport(
            int reportId,
            boolean approve,
            String reviewNoteRaw,
            int reviewerStaffId) {
        String reviewNote = trimToNull(reviewNoteRaw);
        if (!approve && reviewNote == null) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "REVIEW_NOTE_REQUIRED",
                    "A rejection reason is required.");
        }
        if (reviewNote != null && reviewNote.length() > 1000) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_REVIEW_NOTE",
                    "Review note must be 1,000 characters or fewer.");
        }

        Object[] report = blacklistNativeRepository.lockReportForReview(reportId);
        if (report == null) {
            throw ApiException.withErrorCode(
                    HttpStatus.NOT_FOUND,
                    "REPORT_NOT_FOUND",
                    "Blacklist report was not found.");
        }
        String status = report[4] == null ? "" : String.valueOf(report[4]);
        if (!"PENDING_REVIEW".equalsIgnoreCase(status)) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "REPORT_ALREADY_REVIEWED",
                    "This report has already been reviewed.");
        }

        String email = BlacklistNativeRepository.normalizeEmail(report[1] == null ? null : String.valueOf(report[1]));
        String plate = BlacklistNativeRepository.normalizePlate(report[2] == null ? null : String.valueOf(report[2]));
        if (approve) {
            ensureIdentifiersAvailable(email, plate, reportId);
        }

        try {
            blacklistNativeRepository.updateReportReview(
                    reportId,
                    approve ? "ACTIVE" : "REJECTED",
                    reviewerStaffId,
                    reviewNote);
            auditLogService.record(
                    reviewerStaffId,
                    approve ? "BLACKLIST_REPORT_APPROVED" : "BLACKLIST_REPORT_REJECTED",
                    "BlacklistReport",
                    String.valueOf(reportId),
                    "blacklist_id=" + (approve ? reportId : "") + "; review_note=" + safe(reviewNote));
            return blacklistNativeRepository.findReportById(reportId);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    private void ensureIdentifiersAvailable(String normalizedEmail, String normalizedPlate, Integer excludedId) {
        String plateKey = normalizedPlate == null ? null : InputPatterns.normalizePlateKey(normalizedPlate);
        if (blacklistNativeRepository.countActiveIdentifierConflicts(normalizedEmail, plateKey, excludedId) > 0L) {
            throw ApiException.withErrorCode(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_IDENTIFIER",
                    "That email or license plate is already on the blacklist.");
        }
    }

    private void validateEntryFields(
            String nameRaw,
            String emailRaw,
            String plateRaw,
            String reasonRaw,
            boolean isReport,
            String evidenceRaw) {
        String name = trimToNull(nameRaw);
        String email = trimToNull(emailRaw);
        String plate = trimToNull(plateRaw);
        String reason = trimToNull(reasonRaw);
        String evidenceUrl = trimToNull(evidenceRaw);

        if (name == null || name.length() > 100 || !InputPatterns.isValidVietnameseName(name)) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_NAME",
                    "Enter a valid customer name.");
        }
        if (email == null && plate == null) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "IDENTIFIER_REQUIRED",
                    "Enter at least an email address or a license plate.");
        }
        if (email != null && (email.length() > 255 || !InputPatterns.isValidEmail(email))) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_EMAIL",
                    "Enter a valid email address.");
        }
        if (plate != null && (plate.length() > 20 || !InputPatterns.isValidLicensePlate(plate))) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LICENSE_PLATE",
                    "Enter a valid Vietnamese license plate.");
        }
        if (reason != null && reason.length() > 1000) {
            throw ApiException.withErrorCode(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_REASON",
                    "Reason must be 1,000 characters or fewer.");
        }
        if (isReport) {
            if (reason == null) {
                throw ApiException.withErrorCode(
                        HttpStatus.BAD_REQUEST,
                        "REASON_REQUIRED",
                        "A violation reason is required.");
            }
            if (evidenceUrl != null && (evidenceUrl.length() > 2000
                    || !evidenceUrl.matches("(?i)^https?://[^\\s]+$"))) {
                throw ApiException.withErrorCode(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_EVIDENCE_URL",
                        "Evidence must be a valid HTTP or HTTPS URL no longer than 2,000 characters.");
            }
        }
    }

    private Map<String, Object> detailsMap(BlacklistRecord record) {
        if (record == null) {
            return null;
        }
        String reason = trimToNull(record.reason());
        return ApiResponses.obj(
                "reason", reason == null ? "No specific reason was provided by parking staff." : reason,
                "supportPhone", appProperties.getSupport().getPhone());
    }

    private static String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
