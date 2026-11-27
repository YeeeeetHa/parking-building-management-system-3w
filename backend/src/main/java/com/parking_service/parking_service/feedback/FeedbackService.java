package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.feedback.FeedbackMapper.AttachmentDto;
import com.parking_service.parking_service.feedback.FeedbackMapper.FeedbackItemDto;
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
 * Authenticated customer feedback submission, history, and admin triage service.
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
    private final AccountRepository accountRepository;
    private final FeedbackStorageService storageService;
    private final FeedbackMapper feedbackMapper;
    private final MailService mailService;

    @Transactional
    public Integer submitFeedback(
            Integer accountId,
            String feedbackTypeRaw,
            String contentRaw,
            List<MultipartFile> attachments) {
        if (accountId == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Customer sign-in is required.");
        }
        Account account = accountRepository.findById(accountId).orElse(null);
        if (account == null || !"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Customer sign-in is required.");
        }
        if (account.getAccountType() != AccountType.CUSTOMER) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only customer accounts can submit feedback.");
        }

        String feedbackType = blankToNull(feedbackTypeRaw);
        String content = blankToNull(contentRaw);
        if (feedbackType == null || feedbackType.length() > 40) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Feedback type is required and must not exceed 40 characters.");
        }
        if (content == null || content.length() < 10 || content.length() > 2000) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Feedback content must be between 10 and 2000 characters.");
        }

        LocalDateTime now = LocalDateTime.now();
        SupportCase entity = SupportCase.builder()
                .caseCategory("FEEDBACK")
                .account(account)
                .caseType(feedbackType)
                .content(content)
                .priority("MEDIUM")
                .status(STATUS_OPEN)
                .createdAt(now)
                .updatedAt(now)
                .build();

        SupportCase saved = supportCaseRepository.save(entity);
        storageService.saveAttachments(saved, attachments);

        List<CaseAttachment> savedAttachments = attachmentRepository
                .findBySupportCaseCaseIdOrderByAttachmentIdAsc(saved.getCaseId());
        mailService.sendFeedbackConfirmationAsync(saved, savedAttachments);
        return saved.getCaseId();
    }

    @Transactional(readOnly = true)
    public List<FeedbackItemDto> listForCustomer(Integer accountId) {
        if (accountId == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Customer sign-in is required.");
        }
        List<SupportCase> items = supportCaseRepository
                .findByCaseCategoryIgnoreCaseAndAccountAccountIdOrderByCreatedAtDescCaseIdDesc(
                        "FEEDBACK", accountId);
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
    public Map<String, Object> acknowledge(Integer feedbackId, Integer adminAccountId) {
        SupportCase feedback = supportCaseRepository
                .findWithDetailsByCaseIdAndCaseCategoryIgnoreCase(feedbackId, "FEEDBACK")
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Feedback not found."));

        if (!isOpenStatus(feedback.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Only Open feedback can be marked as received.");
        }

        Account admin = adminAccountId == null ? null : accountRepository.findById(adminAccountId).orElse(null);
        feedback.setStatus(STATUS_PROCESSING);
        feedback.setHandledByAccount(admin);
        feedback.setUpdatedAt(LocalDateTime.now());
        supportCaseRepository.save(feedback);

        mailService.sendFeedbackProcessingAsync(feedback);
        return ApiResponses.ok("feedbackId", feedbackId, "status", STATUS_PROCESSING);
    }

    @Transactional
    public Map<String, Object> resolve(Integer feedbackId, Integer adminAccountId, String decision, String reply) {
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
        Account admin = adminAccountId == null ? null : accountRepository.findById(adminAccountId).orElse(null);
        feedback.setStatus(targetStatus);
        feedback.setStaffNote(reply.trim());
        feedback.setHandledByAccount(admin);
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
