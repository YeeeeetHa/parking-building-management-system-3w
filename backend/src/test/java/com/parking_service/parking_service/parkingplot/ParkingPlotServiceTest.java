package com.parking_service.parking_service.parkingplot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.notification.NotificationService;
import com.parking_service.parking_service.parkingplot.dto.AdminPlotSummary;
import com.parking_service.parking_service.parkingplot.dto.CreateParkingPlotRequest;
import com.parking_service.parking_service.parkingplot.dto.VehicleFeeInput;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ParkingPlotServiceTest {

    private final ParkingPlotRepository plotRepo = mock(ParkingPlotRepository.class);
    private final VehicleTypeRepository vehicleTypeRepo = mock(VehicleTypeRepository.class);
    private final AccountRepository accountRepo = mock(AccountRepository.class);
    private final ParkingPlotMapper mapper = new ParkingPlotMapper();
    private final ParkingPlotStorageService storageService = mock(ParkingPlotStorageService.class);
    private final AuditLogService auditService = mock(AuditLogService.class);
    private final NotificationService notificationService = mock(NotificationService.class);

    private final ParkingPlotService service = new ParkingPlotService(
            plotRepo, vehicleTypeRepo, accountRepo, mapper, storageService, auditService, notificationService);

    @Test
    void incompleteOwnerIsBlockedFromCreatingPlot() {
        Account incomplete = Account.builder()
                .accountId(8)
                .accountType(AccountType.PARKING_OWNER)
                .status("ACTIVE")
                .profileCompleted(false)
                .build();
        when(accountRepo.findById(8)).thenReturn(Optional.of(incomplete));

        CreateParkingPlotRequest req = new CreateParkingPlotRequest(
                "Test Lot", "123 Street", "D1", "HCMC",
                new BigDecimal("10.77"), new BigDecimal("106.69"), 50, true, "24/7",
                null, null, List.of(), false, List.of());

        assertThatThrownBy(() -> service.createPlot(8, req))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(api.getError()).isEqualTo("OWNER_PROFILE_INCOMPLETE");
                });
    }

    @Test
    void publishingRequiresAtLeastOneActiveVehicleFee() {
        Account owner = Account.builder()
                .accountId(5)
                .accountType(AccountType.PARKING_OWNER)
                .status("ACTIVE")
                .phone("0901112233")
                .profileCompleted(true)
                .build();
        when(accountRepo.findById(5)).thenReturn(Optional.of(owner));

        CreateParkingPlotRequest req = new CreateParkingPlotRequest(
                "Test Lot", "123 Street", "D1", "HCMC",
                new BigDecimal("10.77"), new BigDecimal("106.69"), 50, true, "24/7",
                null, null, List.of(), false, List.of());

        assertThatThrownBy(() -> service.createPlot(5, req))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getError()).isEqualTo("PLOT_MISSING_VEHICLE_FEES"));
    }

    @Test
    void moderationRequiresNoteForBothSuspendAndRestore() {
        Account owner = Account.builder()
                .accountId(7)
                .accountType(AccountType.PARKING_OWNER)
                .status("ACTIVE")
                .profileCompleted(true)
                .build();
        Account admin = Account.builder()
                .accountId(1)
                .accountType(AccountType.ADMIN)
                .name("Admin")
                .build();
        VehicleType moto = VehicleType.builder().vehicleTypeId((short) 1).code("MOTORBIKE").displayName("Motorbike").build();
        ParkingPlot plot = ParkingPlot.builder()
                .plotId(9)
                .owner(owner)
                .name("Market Lot")
                .status("PUBLISHED")
                .build();
        plot.getVehicleFees().add(ParkingPlotVehicleFee.builder()
                .plot(plot)
                .vehicleType(moto)
                .pricingModel("FLAT_PER_ENTRY")
                .baseFee(new BigDecimal("5000"))
                .active(true)
                .build());

        when(plotRepo.findWithOwnerByPlotId(9)).thenReturn(Optional.of(plot));
        when(accountRepo.findById(1)).thenReturn(Optional.of(admin));
        when(plotRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.moderatePlot(1, 9, "SUSPEND", "   "))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getError()).isEqualTo("MODERATION_NOTE_REQUIRED"));

        AdminPlotSummary suspended = service.moderatePlot(1, 9, "SUSPEND", "Fire clearance expired.");
        assertThat(suspended.status()).isEqualTo("SUSPENDED");
        assertThat(suspended.moderationNote()).isEqualTo("Fire clearance expired.");

        assertThatThrownBy(() -> service.moderatePlot(1, 9, "RESTORE", ""))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getError()).isEqualTo("MODERATION_NOTE_REQUIRED"));

        AdminPlotSummary restored = service.moderatePlot(1, 9, "RESTORE", "Clearance renewed and verified.");
        assertThat(restored.status()).isEqualTo("PUBLISHED");
        assertThat(restored.moderationNote()).isEqualTo("Clearance renewed and verified.");
        verify(notificationService, times(2)).notifyAccount(eq(7), eq("PLOT_MODERATED"), any(), any(), eq("PARKING_PLOT"), eq(9));
    }

    @Test
    void ownerCannotModifySuspendedOrArchivedOrOtherOwnersPlot() {
        Account owner5 = Account.builder().accountId(5).accountType(AccountType.PARKING_OWNER).status("ACTIVE").profileCompleted(true).build();
        ParkingPlot suspended = ParkingPlot.builder().plotId(9).owner(owner5).status("SUSPENDED").build();
        when(accountRepo.findById(5)).thenReturn(Optional.of(owner5));
        when(plotRepo.findWithOwnerByPlotId(9)).thenReturn(Optional.of(suspended));

        assertThatThrownBy(() -> service.patchOwnerPlotStatus(5, 9, "PUBLISHED"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getError()).isEqualTo("PLOT_SUSPENDED_BY_ADMIN"));

        ParkingPlot archived = ParkingPlot.builder().plotId(10).owner(owner5).status("ARCHIVED").build();
        when(plotRepo.findWithOwnerByPlotId(10)).thenReturn(Optional.of(archived));
        assertThatThrownBy(() -> service.patchOwnerPlotStatus(5, 10, "PUBLISHED"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getError()).isEqualTo("PLOT_ARCHIVED_TERMINAL"));

        assertThatThrownBy(() -> service.getOwnerPlot(6, 9))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        // Suppress unused import warning if needed
        assertThat(new VehicleFeeInput((short) 1, 10, "FREE", BigDecimal.ZERO, null, null, null, null, "VND", null, true)).isNotNull();
    }
}
