package com.parking_service.parking_service.customer;

import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff-led customer directory and enforcement endpoints ({@code /api/v1/customers}).
 */
@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerManagementController {

    private final CustomerService customerService;

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')")
    @GetMapping
    public Map<String, Object> listCustomers(
            @RequestParam(name = "page", required = false) String pageRaw,
            @RequestParam(name = "pageSize", required = false) String pageSizeRaw,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "startDate", required = false) String startDateRaw,
            @RequestParam(name = "endDate", required = false) String endDateRaw) {
        int pageSize = parsePositiveInt(pageSizeRaw, 10, 50);
        int page = parsePositiveInt(pageRaw, 1, Integer.MAX_VALUE);
        return customerService.listDirectory(
                q,
                status,
                parseDate(startDateRaw),
                parseDate(endDateRaw),
                page,
                pageSize);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')")
    @GetMapping("/{id}")
    public Map<String, Object> getCustomer(@PathVariable("id") String idRaw) {
        int customerId = parseCustomerId(idRaw);
        return ApiResponses.ok("customer", customerService.getCustomerDetail(customerId));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PutMapping("/{id}/status")
    public Map<String, Object> updateStatus(
            @PathVariable("id") String idRaw,
            @FlexiblePayload StatusUpdateRequest payload) {
        int customerId = parseCustomerId(idRaw);
        String cleanStatus = customerService.updateStatus(customerId, payload.status());
        return ApiResponses.ok(
                "message",
                "Customer profile state transitioned successfully to " + cleanStatus + ".");
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping("/{id}/blacklist")
    public Map<String, Object> blacklistCustomer(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload BlacklistRequest payload) {
        int customerId = parseCustomerId(idRaw);
        customerService.blacklistCustomer(customerId, principal.staffId(), payload.reason());
        return ApiResponses.ok(
                "message",
                "Customer identifiers registered to system blacklist and account status suspended.");
    }

    private int parseCustomerId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid customer account ID.");
        }
    }

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) {
                return defaultValue;
            }
            return Math.min(value, max);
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

    public record StatusUpdateRequest(String status) {
    }

    public record BlacklistRequest(String reason) {
    }
}
