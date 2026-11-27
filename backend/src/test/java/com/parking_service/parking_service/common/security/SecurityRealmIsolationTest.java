package com.parking_service.parking_service.common.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.parking_service.parking_service.account.AccountManagementController;
import com.parking_service.parking_service.account.AccountMapper;
import com.parking_service.parking_service.account.AccountService;
import com.parking_service.parking_service.account.CustomerPortalController;
import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.config.SecurityConfig;
import com.parking_service.parking_service.common.config.WebMvcConfig;
import com.parking_service.parking_service.common.web.FlexiblePayloadArgumentResolver;
import com.parking_service.parking_service.common.web.GlobalExceptionHandler;
import com.parking_service.parking_service.owner.OwnerProfileController;
import com.parking_service.parking_service.owner.OwnerProfileService;
import com.parking_service.parking_service.parkingplot.GeocodingService;
import com.parking_service.parking_service.parkingplot.ParkingMapController;
import com.parking_service.parking_service.parkingplot.ParkingPlotService;
import com.parking_service.parking_service.parkingplot.fee.ParkingFeeCalculationService;
import com.parking_service.parking_service.parkingplot.fee.dto.FeeCalculationResponse;
import com.parking_service.parking_service.systemconfig.SystemConfigController;
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
    SystemConfigController.class,
    CustomerPortalController.class,
    AccountManagementController.class,
    OwnerProfileController.class,
    ParkingMapController.class
})
@Import({
    SecurityConfig.class,
    WebMvcConfig.class,
    FlexiblePayloadArgumentResolver.class,
    GlobalExceptionHandler.class
})
@EnableConfigurationProperties(AppProperties.class)
class SecurityRealmIsolationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RedisSessionService sessionService;

    @MockitoBean
    private SystemConfigService systemConfigService;

    @MockitoBean
    private AuditLogService auditLogService;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private OwnerProfileService ownerProfileService;

    @MockitoBean
    private ParkingPlotService parkingPlotService;

    @MockitoBean
    private ParkingFeeCalculationService feeCalculationService;

    @MockitoBean
    private GeocodingService geocodingService;

    @Test
    void publicMapAndConfigEndpointsWorkWithoutAuth() throws Exception {
        when(systemConfigService.getAllValues()).thenReturn(Map.of(
                "PARKING_IMAGE_MAX_COUNT", "5",
                "PARKING_IMAGE_ALLOWED_TYPES", ".jpg,.jpeg,.png,.webp",
                "DB_PASSWORD_SECRET", "hidden"));
        when(parkingPlotService.searchPublicPlots(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(Map.of("success", true, "content", List.of(), "page", 0, "size", 50, "totalElements", 0L));
        when(feeCalculationService.calculateForPublishedPlot(anyInt(), any()))
                .thenReturn(new FeeCalculationResponse(
                        1, (short) 3, "4-Seat Car / Sedan", "HOURLY", "VND",
                        120, 2, 1, 0, BigDecimal.ZERO, new BigDecimal("35000"), null, false, List.of()));

        mockMvc.perform(get("/api/v1/public/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.PARKING_IMAGE_MAX_COUNT").value("5"))
                .andExpect(jsonPath("$.PARKING_IMAGE_ALLOWED_TYPES").value(".jpg,.jpeg,.png,.webp"))
                .andExpect(jsonPath("$.DB_PASSWORD_SECRET").doesNotExist());

        mockMvc.perform(get("/api/v1/public/parking-plots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/v1/public/parking-plots/1/calculate-fee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleTypeId\":3,\"durationMinutes\":120}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFee").value(35000));
    }

    @Test
    void unauthenticatedRequestsToProtectedEndpointsReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/geocode").param("q", "Ben Thanh"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/customer/profile"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/owner/profile"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/accounts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unifiedRealmEnforcesRoleIsolationAcrossCustomerOwnerAndAdmin() throws Exception {
        when(sessionService.getSession("cust-tok"))
                .thenReturn(new RedisSessionService.AccountSessionData(10, "CUSTOMER"));
        when(sessionService.getSession("owner-tok"))
                .thenReturn(new RedisSessionService.AccountSessionData(5, "PARKING_OWNER"));
        when(sessionService.getSession("admin-tok"))
                .thenReturn(new RedisSessionService.AccountSessionData(1, "ADMIN"));
        when(accountService.getCustomerProfile(10)).thenReturn(
                new AccountMapper.AccountSummaryDto(
                        10, "CUSTOMER", "Anh", "anh@example.com", "", "", "", "", "", "", "", true, "ACTIVE", ""));
        when(ownerProfileService.getOwnerProfile(5)).thenReturn(Map.of("success", true, "profileCompleted", true));
        when(accountService.listAccounts(any(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(Map.of("success", true, "accounts", List.of()));

        // CUSTOMER allowed on /customer/**, forbidden on /owner/** and /admin/**
        mockMvc.perform(get("/api/v1/customer/profile").cookie(new Cookie("SP_AUTH", "cust-tok")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.accountId").value(10));
        mockMvc.perform(get("/api/v1/owner/profile").cookie(new Cookie("SP_AUTH", "cust-tok")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/accounts").cookie(new Cookie("SP_AUTH", "cust-tok")))
                .andExpect(status().isForbidden());

        // PARKING_OWNER allowed on /owner/**, forbidden on /customer/** and /admin/**
        mockMvc.perform(get("/api/v1/owner/profile").header("Authorization", "Bearer owner-tok"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileCompleted").value(true));
        mockMvc.perform(get("/api/v1/customer/profile").header("Authorization", "Bearer owner-tok"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/accounts").header("Authorization", "Bearer owner-tok"))
                .andExpect(status().isForbidden());

        // ADMIN allowed on /admin/** and /system-config, rejects unsafe .svg config
        mockMvc.perform(get("/api/v1/admin/accounts").cookie(new Cookie("SP_AUTH", "admin-tok")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(put("/api/v1/system-config")
                        .header("Authorization", "Bearer admin-tok")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("key=PARKING_IMAGE_MAX_COUNT&value=8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(put("/api/v1/system-config")
                        .header("Authorization", "Bearer admin-tok")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("key=PARKING_IMAGE_ALLOWED_TYPES&value=.svg,.png"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }
}
