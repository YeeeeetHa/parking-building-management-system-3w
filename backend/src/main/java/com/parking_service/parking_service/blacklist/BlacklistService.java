package com.parking_service.parking_service.blacklist;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistRecord;
import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistReportRecord;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrative business rules for active blacklist entries and violation reports.
 */
@Service
@RequiredArgsConstructor
public class BlacklistService {

    private final BlacklistNativeRepository blacklistNativeRepository;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public List<BlacklistRecord> findAllActive() {
        return blacklistNativeRepository.findAllActive();
    }

    @Transactional(readOnly = true)
    public List<BlacklistReportRecord> findReports(Integer reporterAccountId) {
        return blacklistNativeRepository.findReports(reporterAccountId);
    }

    @Transactional
    public BlacklistRecord createManual(
            String customerName,
            String email,
            String licensePlate,
            String reason,
            int actorAccountId) {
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
            Integer accountId = blacklistNativeRepository.resolveAccountIdByEmail(normEmail);
            int createdId = blacklistNativeRepository.insertManualActive(
                    accountId, name, normEmail, normPlate, normReason, actorAccountId);
            auditLogService.record(
                    actorAccountId,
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
            int actorAccountId) {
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
            Integer accountId = blacklistNativeRepository.resolveAccountIdByEmail(normEmail);
            blacklistNativeRepository.updateEntry(
                    blacklistId, accountId, name, normEmail, normPlate, normReason, actorAccountId);
            auditLogService.record(
                    actorAccountId,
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
    public void deleteEntry(int blacklistId, int actorAccountId) {
        Object[] identifiers = blacklistNativeRepository.lockForDelete(blacklistId);
        if (identifiers == null) {
            throw ApiException.withErrorCode(HttpStatus.NOT_FOUND, "NOT_FOUND", "Blacklist entry was not found.");
        }
        blacklistNativeRepository.deleteByIdNative(blacklistId);
        String emailVal = identifiers[0] == null ? "" : String.valueOf(identifiers[0]);
        String plateVal = identifiers[1] == null ? "" : String.valueOf(identifiers[1]);
        auditLogService.record(
                actorAccountId,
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
            int reporterAccountId) {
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
            Integer accountId = blacklistNativeRepository.resolveAccountIdByEmail(normEmail);
            int reportId = blacklistNativeRepository.insertReportedPending(
                    accountId, name, normEmail, normPlate, normReason, normEvidence, reporterAccountId);
            auditLogService.record(
                    reporterAccountId,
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
            int reviewerAccountId) {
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
                    reviewerAccountId,
                    reviewNote);
            auditLogService.record(
                    reviewerAccountId,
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
            String customerName,
            String emailRaw,
            String plateRaw,
            String reasonRaw,
            boolean requireReason,
            String evidenceUrl) {
        String name = trimToNull(customerName);
        if (name == null || name.length() > 100 || !InputPatterns.isValidEnglishVietnameseName(name)) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "INVALID_CUSTOMER_NAME",
                    "Enter a valid customer name (English or Vietnamese letters, 2-100 characters).");
        }
        String email = trimToNull(emailRaw);
        String plate = trimToNull(plateRaw);
        if (email == null && plate == null) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "MISSING_IDENTIFIER",
                    "Provide at least an email address or a license plate.");
        }
        if (email != null && (email.length() > 100 || !InputPatterns.isValidEmail(email))) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "INVALID_EMAIL",
                    "Enter a valid email address.");
        }
        if (plate != null && (plate.length() > 20 || !InputPatterns.isValidLicensePlate(plate))) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "INVALID_LICENSE_PLATE",
                    "Enter a valid Vietnamese license plate (e.g., 59A1-12345 or 30A-123.45).");
        }
        String reason = trimToNull(reasonRaw);
        if (requireReason && reason == null) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "REASON_REQUIRED",
                    "Violation reason is required.");
        }
        if (reason != null && reason.length() > 1000) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "INVALID_REASON",
                    "Reason must be 1,000 characters or fewer.");
        }
        String evidence = trimToNull(evidenceUrl);
        if (evidence != null && evidence.length() > 500) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, "INVALID_EVIDENCE_URL",
                    "Evidence URL must be 500 characters or fewer.");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
