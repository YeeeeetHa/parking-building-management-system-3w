package com.parking_service.parking_service.operationalexception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.web.ApiException;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OperationalExceptionWorkflowTest {

    private final OperationalExceptionRepository repo = mock(OperationalExceptionRepository.class);
    private final AccountRepository accountRepo = mock(AccountRepository.class);
    private final AuditLogService auditService = mock(AuditLogService.class);
    private final OperationalExceptionService service = new OperationalExceptionService(
            repo, mock(OperationalExceptionMapper.class), accountRepo, auditService);

    @Test
    void enforcesRetryCapAndNoteRequirements() {
        OperationalException failedMaxRetries = OperationalException.builder()
                .exceptionId(10)
                .status("FAILED")
                .retryCount(3)
                .build();
        when(repo.findById(10)).thenReturn(Optional.of(failedMaxRetries));

        assertThatThrownBy(() -> service.applyAction(10, "retry", null, 1))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Retry limit of 3");

        assertThatThrownBy(() -> service.applyAction(10, "reject", "  ", 1))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("note is required");
    }

    @Test
    void allowsValidRetryAndResolveTransitions() {
        OperationalException failedItem = OperationalException.builder()
                .exceptionId(11)
                .status("FAILED")
                .retryCount(1)
                .build();
        when(repo.findById(11)).thenReturn(Optional.of(failedItem));
        when(accountRepo.findById(2)).thenReturn(Optional.of(
                Account.builder().accountId(2).accountType(AccountType.ADMIN).build()));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> retryRes = service.applyAction(11, "retry", null, 2);
        assertThat(retryRes.get("status")).isEqualTo("PROCESSING");
        assertThat(retryRes.get("retryCount")).isEqualTo(2);

        Map<String, Object> resolveRes = service.applyAction(11, "resolve", "Handled manually", 2);
        assertThat(resolveRes.get("status")).isEqualTo("RESOLVED");
    }
}
