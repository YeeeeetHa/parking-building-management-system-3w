package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.customer.Customer;
import com.parking_service.parking_service.customer.CustomerRepository;
import com.parking_service.parking_service.feedback.FeedbackMapper.AttachmentDto;
import com.parking_service.parking_service.feedback.FeedbackMapper.FeedbackItemDto;
import com.parking_service.parking_service.staff.Staff;
import com.parking_service.parking_service.staff.StaffRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Feedback submission, customer history, and staff triage service.
 */
@Service
@RequiredArgsConstructor
public class FeedbackService {

    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_PROCESSING = "IN_PROGRESS";
    private static final String STATUS_CONFIRMED = "RESOLVED";
    private static final String STATUS_REJECTED = "REJECTED";

    private final SupportCaseRepository supportCaseRepository;
    private final CaseAttachmentRepository attachmentRepository;
    private final CustomerRepository customerRepository;
    private final StaffRepository staffRepository;
    private final FeedbackStorageService storageService;
    private final FeedbackMapper feedbackMapper;
    private final MailService mailService;

    @Transactional
    public Integer submitFeedback(
            boolean requireCustomerAuth,
            Integer resolvedCustomerId,
            String customerNameRaw,
            String emailRaw,
            String feedbackTypeRaw,
            String contentRaw,
            List<MultipartFile> attachments) {
        Customer customer = resolvedCustomerId == null
                ? null
                : customerRepository.findById(resolvedCustomerId).orElse(null);

        if (requireCustomerAuth && (resolvedCustomerId == null || customer == null)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Customer sign-in is required.");
        }

        String customerName = blankToNull(customerNameRaw);
        String email = blankToNull(emailRaw);
        String feedbackType = blankToNull(feedbackTypeRaw);
        String content = blankToNull(contentRaw);

        LocalDateTime now = LocalDateTime.now();
        SupportCase entity = SupportCase.builder()
                .caseCategory("FEEDBACK")
                .caseType(feedbackType)
                .content(content)
                .priority("MEDIUM")
                .status(STATUS_OPEN)
                .createdAt(now)
                .updatedAt(now)
                .build();

        if (customer != null) {
            entity.setCustomer(customer);
            if (feedbackType == null || content == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Issue type and description are required.");
            }
        } else {
            entity.setGuestName(customerName);
            entity.setGuestEmail(email);
            if (customerName == null || feedbackType == null || content == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Full name, issue type, and description are required.");
            }
            if (!InputPatterns.isValidVietnameseName(customerName)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Customer name must contain only letters, spaces, apostrophes, dots, or hyphens.");
            }
            if (email == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Email is required for guest feedback submissions.");
            }
            if (!InputPatterns.isValidEmail(email)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid email address format.");
            }
        }

        SupportCase saved = supportCaseRepository.save(entity);
        storageService.saveAttachments(saved, attachments);

        List<CaseAttachment> savedAttachments = attachmentRepository
                .findBySupportCaseCaseIdOrderByAttachmentIdAsc(saved.getCaseId());
        mailService.sendFeedbackConfirmationAsync(saved, savedAttachments);
        return saved.getCaseId();
    }

    @Transactional(readOnly = true)
    public List<FeedbackItemDto> listForCustomer(Integer customerId) {
        if (customerId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Customer sign-in is required.");
        }
        List<SupportCase> items = supportCaseRepository
                .findByCaseCategoryIgnoreCaseAndCustomerCustomerIdOrderByCreatedAtDescCaseIdDesc(
                        "FEEDBACK", customerId);
        return mapWithAttachments(items);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listDirectory(
            String statusRaw,
            String typeRaw,
            LocalDate dateFrom,
            LocalDate dateTo,
            String sortRaw,
            int page,
            int pageSize) {
        String status = statusRaw != null && !statusRaw.trim().isEmpty()
                && !"all".equalsIgnoreCase(statusRaw.trim())
                ? statusRaw.trim().toLowerCase(Locale.ROOT)
                : null;
        String type = blankToNull(typeRaw);
        LocalDateTime start = dateFrom != null ? dateFrom.atStartOfDay() : null;
        LocalDateTime endExclusive = dateTo != null ? dateTo.plusDays(1).atStartOfDay() : null;

        Specification<SupportCase> spec = FeedbackSpecifications.withFilter(status, type, start, endExclusive);
        Sort sort = resolveSort(sortRaw);
        Page<SupportCase> result = supportCaseRepository.findAll(
                spec, PageRequest.of(Math.max(0, page - 1), pageSize, sort));

        int total = (int) result.getTotalElements();
        int totalPages = result.getTotalPages();
        int effectivePage = page;
        if (totalPages > 0 && page > totalPages) {
            effectivePage = totalPages;
            result = supportCaseRepository.findAll(spec, PageRequest.of(effectivePage - 1, pageSize, sort));
        } else if (total == 0) {
            effectivePage = 1;
        }

        List<FeedbackItemDto> feedbacks = mapWithAttachments(result.getContent());
        return ApiResponses.ok(
                "feedbacks", feedbacks,
                "page", effectivePage,
                "pageSize", pageSize,
                "total", total,
                "totalPages", totalPages);
    }

    @Transactional
    public Map<String, Object> acknowledge(Integer feedbackId, Integer staffId) {
        SupportCase feedback = supportCaseRepository
                .findWithDetailsByCaseIdAndCaseCategoryIgnoreCase(feedbackId, "FEEDBACK")
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Feedback not found."));

        if (!isOpenStatus(feedback.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Only Open feedback can be marked as received.");
        }

        Staff staff = staffId == null ? null : staffRepository.findById(staffId).orElse(null);
        feedback.setStatus(STATUS_PROCESSING);
        feedback.setHandledByStaff(staff);
        feedback.setUpdatedAt(LocalDateTime.now());
        supportCaseRepository.save(feedback);

        mailService.sendFeedbackProcessingAsync(feedback);
        return ApiResponses.ok("feedbackId", feedbackId, "status", STATUS_PROCESSING);
    }

    @Transactional
    public Map<String, Object> resolve(Integer feedbackId, Integer staffId, String decision, String reply) {
        SupportCase feedback = supportCaseRepository
                .findWithDetailsByCaseIdAndCaseCategoryIgnoreCase(feedbackId, "FEEDBACK")
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Feedback not found."));

        if (!isProcessingStatus(feedback.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Only Processing feedback can be resolved.");
        }
        String decTrim = decision == null ? "" : decision.trim();
        boolean acceptConfirmed = "Confirmed".equalsIgnoreCase(decTrim) || STATUS_CONFIRMED.equalsIgnoreCase(decTrim);
        boolean acceptRejected = STATUS_REJECTED.equalsIgnoreCase(decTrim);
        if (!acceptConfirmed && !acceptRejected) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "decision must be Confirmed or Rejected.");
        }
        if (reply == null || reply.trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reply to customer is required.");
        }

        String targetStatus = acceptConfirmed ? STATUS_CONFIRMED : STATUS_REJECTED;
        Staff staff = staffId == null ? null : staffRepository.findById(staffId).orElse(null);
        feedback.setStatus(targetStatus);
        feedback.setStaffNote(reply.trim());
        feedback.setHandledByStaff(staff);
        feedback.setUpdatedAt(LocalDateTime.now());
        if (feedback.getResolvedAt() == null) {
            feedback.setResolvedAt(LocalDateTime.now());
        }
        supportCaseRepository.save(feedback);

        mailService.sendFeedbackResolutionAsync(feedback, targetStatus, reply.trim());
        return ApiResponses.ok("feedbackId", feedbackId, "status", targetStatus);
    }

    private List<FeedbackItemDto> mapWithAttachments(List<SupportCase> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = items.stream()
                .map(SupportCase::getCaseId)
                .filter(id -> id != null)
                .toList();
        Map<Integer, List<AttachmentDto>> grouped = new HashMap<>();
        if (!ids.isEmpty()) {
            List<CaseAttachment> atts = attachmentRepository
                    .findBySupportCaseCaseIdInOrderBySupportCaseCaseIdAscAttachmentIdAsc(ids);
            for (CaseAttachment att : atts) {
                Integer caseId = att.getSupportCase().getCaseId();
                grouped.computeIfAbsent(caseId, k -> new ArrayList<>())
                        .add(feedbackMapper.toAttachmentDto(att));
            }
        }
        return items.stream()
                .map(fb -> feedbackMapper.toItemDto(fb, grouped.getOrDefault(fb.getCaseId(), Collections.emptyList())))
                .toList();
    }

    private Sort resolveSort(String sortRaw) {
        String normalized = sortRaw == null ? "id" : sortRaw.trim().toLowerCase(Locale.ROOT);
        if ("newest".equals(normalized)) {
            return Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "caseId"));
        }
        if ("oldest".equals(normalized)) {
            return Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "caseId"));
        }
        return Sort.by(Sort.Direction.ASC, "caseId");
    }

    private static boolean isOpenStatus(String status) {
        String s = status == null ? "" : status.trim().toLowerCase(Locale.ROOT);
        return "open".equals(s) || "pending".equals(s) || "new".equals(s);
    }

    private static boolean isProcessingStatus(String status) {
        String s = status == null ? "" : status.trim().toLowerCase(Locale.ROOT);
        return "processing".equals(s) || "in_progress".equals(s);
    }

    private static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
