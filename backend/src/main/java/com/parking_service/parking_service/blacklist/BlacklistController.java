package com.parking_service.parking_service.blacklist;

import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistRecord;
import com.parking_service.parking_service.blacklist.BlacklistNativeRepository.BlacklistReportRecord;
import com.parking_service.parking_service.common.security.AccountPrincipal;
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
 * Administrative blacklist management and violation report endpoints ({@code ROLE_ADMIN} only).
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class BlacklistController {

    private final BlacklistService blacklistService;

    @GetMapping("/blacklist")
    public Map<String, Object> listActiveEntries() {
        return ApiResponses.ok(
                "entries", blacklistService.findAllActive(),
                "debts", Collections.emptyList());
    }

    @PostMapping("/blacklist")
    public ResponseEntity<Map<String, Object>> createEntry(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload BlacklistPayload payload) {
        BlacklistRecord record = blacklistService.createManual(
                payload.customerName(),
                payload.email(),
                payload.licensePlate(),
                payload.reason(),
                principal.accountId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok("message", "Account added to blacklist.", "entry", record));
    }

    @PutMapping("/blacklist/{id}")
    public Map<String, Object> updateEntry(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload BlacklistPayload payload) {
        int blacklistId = parseId(idRaw, "INVALID_ID", "Invalid blacklist ID.");
        BlacklistRecord record = blacklistService.updateManual(
                blacklistId,
                payload.customerName(),
                payload.email(),
                payload.licensePlate(),
                payload.reason(),
                principal.accountId());
        return ApiResponses.ok("message", "Blacklist entry updated.", "entry", record);
    }

    @DeleteMapping("/blacklist/{id}")
    public Map<String, Object> deleteEntry(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("id") String idRaw) {
        int blacklistId = parseId(idRaw, "INVALID_ID", "Invalid blacklist ID.");
        blacklistService.deleteEntry(blacklistId, principal.accountId());
        return ApiResponses.ok("message", "Entry removed from blacklist.");
    }

    @GetMapping("/blacklist-reports")
    public Map<String, Object> listReports() {
        return ApiResponses.ok("reports", blacklistService.findReports(null));
    }

    @PostMapping("/blacklist-reports")
    public ResponseEntity<Map<String, Object>> createReport(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload BlacklistPayload payload) {
        BlacklistReportRecord report = blacklistService.createReport(
                payload.customerName(),
                payload.email(),
                payload.licensePlate(),
                payload.reason(),
                payload.evidenceUrl(),
                principal.accountId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok(
                        "message", "Violation report submitted for review.",
                        "report", report));
    }

    @PostMapping("/blacklist-reports/{id}/approve")
    public Map<String, Object> approveReport(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload ReviewPayload payload) {
        int reportId = parseId(idRaw, "INVALID_REPORT_ID", "Invalid blacklist report ID.");
        BlacklistReportRecord report = blacklistService.reviewReport(
                reportId, true, payload.reviewNote(), principal.accountId());
        return ApiResponses.ok(
                "message", "Report approved and blacklist enforced.",
                "report", report);
    }

    @PostMapping("/blacklist-reports/{id}/reject")
    public Map<String, Object> rejectReport(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload ReviewPayload payload) {
        int reportId = parseId(idRaw, "INVALID_REPORT_ID", "Invalid blacklist report ID.");
        BlacklistReportRecord report = blacklistService.reviewReport(
                reportId, false, payload.reviewNote(), principal.accountId());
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
