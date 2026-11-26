package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.common.security.AuthCookieSupport;
import com.parking_service.parking_service.common.security.CustomerPrincipal;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Public, customer, and staff feedback endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;
    private final RedisSessionService sessionService;

    @PostMapping(value = "/public/feedback", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitPublicFeedback(
            HttpServletRequest request,
            @RequestParam(name = "customerName", required = false) String customerName,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "feedbackType", required = false) String feedbackType,
            @RequestParam(name = "content", required = false) String content,
            @RequestPart(name = "attachments", required = false) List<MultipartFile> attachments) {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.CUST_AUTH_COOKIE);
        Integer customerId = token == null ? null : sessionService.getCustomerIdByToken(token);
        Integer id = feedbackService.submitFeedback(
                false, customerId, customerName, email, feedbackType, content, attachments);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponses.ok("feedbackId", id));
    }

    @PostMapping(value = "/customer/feedback", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitCustomerFeedback(
            @AuthenticationPrincipal CustomerPrincipal principal,
            @RequestParam(name = "customerName", required = false) String customerName,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "feedbackType", required = false) String feedbackType,
            @RequestParam(name = "content", required = false) String content,
            @RequestPart(name = "attachments", required = false) List<MultipartFile> attachments) {
        Integer id = feedbackService.submitFeedback(
                true, principal.customerId(), customerName, email, feedbackType, content, attachments);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponses.ok("feedbackId", id));
    }

    @GetMapping("/customer/feedback")
    public List<FeedbackMapper.FeedbackItemDto> listCustomerFeedback(
            @AuthenticationPrincipal CustomerPrincipal principal) {
        return feedbackService.listForCustomer(principal.customerId());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @GetMapping("/feedback")
    public Map<String, Object> listStaffFeedback(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "feedbackType", required = false) String feedbackType,
            @RequestParam(name = "dateFrom", required = false) String dateFrom,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "dateTo", required = false) String dateTo,
            @RequestParam(name = "to", required = false) String to,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = "page", required = false) String pageRaw,
            @RequestParam(name = "pageSize", required = false) String pageSizeRaw) {
        int pageSize = parsePositiveInt(pageSizeRaw, 10, 50);
        int page = parsePositiveInt(pageRaw, 1, Integer.MAX_VALUE);
        String resolvedType = (type != null && !type.isBlank()) ? type : feedbackType;
        LocalDate start = parseDate((dateFrom != null && !dateFrom.isBlank()) ? dateFrom : from);
        LocalDate end = parseDate((dateTo != null && !dateTo.isBlank()) ? dateTo : to);
        return feedbackService.listDirectory(status, resolvedType, start, end, sort, page, pageSize);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @PostMapping("/feedback/{id}/acknowledge")
    public Map<String, Object> acknowledge(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw) {
        int feedbackId = parseFeedbackId(idRaw);
        return feedbackService.acknowledge(feedbackId, principal.staffId());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF')")
    @PostMapping("/feedback/{id}/resolve")
    public Map<String, Object> resolve(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @FlexiblePayload ResolveRequest payload) {
        int feedbackId = parseFeedbackId(idRaw);
        return feedbackService.resolve(feedbackId, principal.staffId(), payload.decision(), payload.reply());
    }

    private int parseFeedbackId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid feedbackId.");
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

    public record ResolveRequest(String decision, String reply) {
    }
}
