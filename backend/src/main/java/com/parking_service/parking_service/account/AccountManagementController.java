package com.parking_service.parking_service.account;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative unified account directory and lifecycle endpoints ({@code /api/v1/admin/accounts/**}).
 */
@RestController
@RequestMapping("/api/v1/admin/accounts")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AccountManagementController {

    private final AccountService accountService;

    @GetMapping
    public Map<String, Object> listAccounts(
            @RequestParam(name = "accountType", required = false) String accountType,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "profileCompleted", required = false) String profileCompleted,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "startDate", required = false) String startDateRaw,
            @RequestParam(name = "endDate", required = false) String endDateRaw,
            @RequestParam(name = "page", required = false) String pageRaw,
            @RequestParam(name = "pageSize", required = false) String pageSizeRaw) {
        int pageSize = parsePositiveInt(pageSizeRaw, 10, 100);
        int page = parsePositiveInt(pageRaw, 1, Integer.MAX_VALUE);
        return accountService.listAccounts(
                accountType,
                status,
                profileCompleted,
                q,
                parseDate(startDateRaw),
                parseDate(endDateRaw),
                page,
                pageSize);
    }

    @GetMapping("/{accountId}")
    public Map<String, Object> getAccount(@PathVariable("accountId") String idRaw) {
        int accountId = parseId(idRaw);
        return ApiResponses.ok("account", accountService.getAccountDetail(accountId));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createAccount(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload CreateAccountRequest payload) {
        AccountMapper.AccountSummaryDto created = accountService.createAccountByAdmin(
                principal.accountId(),
                payload.accountType(),
                payload.name(),
                payload.email(),
                payload.phone(),
                payload.password(),
                payload.businessName(),
                payload.identityCard(),
                payload.address());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok("message", "Account created successfully.", "account", created));
    }

    @PutMapping("/{accountId}")
    public Map<String, Object> updateAccount(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("accountId") String idRaw,
            @FlexiblePayload UpdateAccountRequest payload) {
        int accountId = parseId(idRaw);
        AccountMapper.AccountSummaryDto updated = accountService.updateAccountByAdmin(
                principal.accountId(),
                accountId,
                payload.name(),
                payload.email(),
                payload.phone(),
                payload.businessName(),
                payload.address());
        return ApiResponses.ok("message", "Account updated successfully.", "account", updated);
    }

    @PatchMapping("/{accountId}/status")
    public Map<String, Object> updateStatus(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("accountId") String idRaw,
            @FlexiblePayload StatusPatchRequest payload) {
        int accountId = parseId(idRaw);
        AccountMapper.AccountSummaryDto updated = accountService.updateAccountStatusByAdmin(
                principal.accountId(), accountId, payload.status(), payload.reason());
        return ApiResponses.ok("message", "Account status updated.", "account", updated);
    }

    @PostMapping("/{accountId}/blacklist")
    public Map<String, Object> blacklistAccount(
            @AuthenticationPrincipal AccountPrincipal principal,
            @PathVariable("accountId") String idRaw,
            @FlexiblePayload BlacklistRequest payload) {
        int accountId = parseId(idRaw);
        accountService.blacklistAccountByAdmin(principal.accountId(), accountId, payload.reason());
        return ApiResponses.ok("message", "Account added to blacklist and suspended.");
    }

    private int parseId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_ID", "Invalid account ID.");
        }
    }

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            return value < 1 ? defaultValue : Math.min(value, max);
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    public record CreateAccountRequest(
            String accountType,
            String name,
            String email,
            String phone,
            String password,
            String businessName,
            String identityCard,
            String address) {
    }

    public record UpdateAccountRequest(
            String name,
            String email,
            String phone,
            String businessName,
            String address) {
    }

    public record StatusPatchRequest(String status, String reason) {
    }

    public record BlacklistRequest(String reason) {
    }
}
