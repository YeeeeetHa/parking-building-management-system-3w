package com.parking_service.parking_service.operationalexception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.staff.Staff;
import com.parking_service.parking_service.staff.StaffRepository;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OperationalExceptionWorkflowTest {

    private final OperationalExceptionRepository repo = mock(OperationalExceptionRepository.class);
    private final StaffRepository staffRepo = mock(StaffRepository.class);
    private final AuditLogService auditService = mock(AuditLogService.class);
    private final OperationalExceptionService service = new OperationalExceptionService(
            repo, mock(OperationalExceptionMapper.class), staffRepo, auditService);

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
        when(staffRepo.findById(2)).thenReturn(Optional.of(Staff.builder().staffId(2).build()));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> retryRes = service.applyAction(11, "retry", null, 2);
        assertThat(retryRes.get("status")).isEqualTo("PROCESSING");
        assertThat(retryRes.get("retryCount")).isEqualTo(2);

        Map<String, Object> resolveRes = service.applyAction(11, "resolve", "Handled manually", 2);
        assertThat(resolveRes.get("status")).isEqualTo("RESOLVED");
    }
}
