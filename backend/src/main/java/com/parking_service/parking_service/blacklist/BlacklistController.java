package com.parking_service.parking_service.blacklist;

import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistRecord;
import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistReportRecord;
import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.Collections;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff blacklist management and violation report endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class BlacklistController {

    private final BlacklistService blacklistService;

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')")
    @GetMapping("/blacklist")
    public Map<String, Object> listActiveEntries() {
        return ApiResponses.ok(
                "entries", blacklistService.findAllActive(),
                "debts", Collections.emptyList());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping("/blacklist")
    public ResponseEntity<Map<String, Object>> createEntry(
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload BlacklistPayload payload) {
        BlacklistRecord record = blacklistService.createManual(
                payload.customerName(),
                payload.email(),
                payload.licensePlate(),
                payload.reason(),
                principal.staffId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok("message", "Customer added to blacklist.", "entry", record));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PutMapping("/blacklist/{id}")
    public Map<String, Object> updateEntry(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload BlacklistPayload payload) {
        int blacklistId = parseId(idRaw, "INVALID_ID", "Invalid blacklist ID.");
        BlacklistRecord record = blacklistService.updateManual(
                blacklistId,
                payload.customerName(),
                payload.email(),
                payload.licensePlate(),
                payload.reason(),
                principal.staffId());
        return ApiResponses.ok("message", "Blacklist entry updated.", "entry", record);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @DeleteMapping("/blacklist/{id}")
    public Map<String, Object> deleteEntry(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw) {
        int blacklistId = parseId(idRaw, "INVALID_ID", "Invalid blacklist ID.");
        blacklistService.deleteEntry(blacklistId, principal.staffId());
        return ApiResponses.ok("message", "Customer removed from blacklist.");
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')")
    @GetMapping("/blacklist-reports")
    public Map<String, Object> listReports(@AuthenticationPrincipal StaffPrincipal principal) {
        boolean canReview = "ADMIN".equalsIgnoreCase(principal.role())
                || "MANAGER".equalsIgnoreCase(principal.role());
        return ApiResponses.ok(
                "reports",
                blacklistService.findReports(canReview ? null : principal.staffId()));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')")
    @PostMapping("/blacklist-reports")
    public ResponseEntity<Map<String, Object>> createReport(
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload BlacklistPayload payload) {
        BlacklistReportRecord report = blacklistService.createReport(
                payload.customerName(),
                payload.email(),
                payload.licensePlate(),
                payload.reason(),
                payload.evidenceUrl(),
                principal.staffId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok(
                        "message", "Violation report submitted for review.",
                        "report", report));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping("/blacklist-reports/{id}/approve")
    public Map<String, Object> approveReport(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload ReviewPayload payload) {
        int reportId = parseId(idRaw, "INVALID_REPORT_ID", "Invalid blacklist report ID.");
        BlacklistReportRecord report = blacklistService.reviewReport(
                reportId, true, payload.reviewNote(), principal.staffId());
        return ApiResponses.ok(
                "message", "Report approved and blacklist enforced.",
                "report", report);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping("/blacklist-reports/{id}/reject")
    public Map<String, Object> rejectReport(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload ReviewPayload payload) {
        int reportId = parseId(idRaw, "INVALID_REPORT_ID", "Invalid blacklist report ID.");
        BlacklistReportRecord report = blacklistService.reviewReport(
                reportId, false, payload.reviewNote(), principal.staffId());
        return ApiResponses.ok(
                "message", "Report rejected without changing the blacklist.",
                "report", report);
    }

    private int parseId(String raw, String errorCode, String message) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw ApiException.withErrorCode(HttpStatus.BAD_REQUEST, errorCode, message);
        }
    }

    public record BlacklistPayload(
            String customerName,
            String email,
            String licensePlate,
            String reason,
            String evidenceUrl) {
    }

    public record ReviewPayload(String reviewNote) {
    }
}
