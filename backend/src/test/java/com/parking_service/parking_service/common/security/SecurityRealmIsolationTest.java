package com.parking_service.parking_service.common.security;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.config.AppProperties;
import com.parking_service.parking_service.common.config.SecurityConfig;
import com.parking_service.parking_service.common.config.WebMvcConfig;
import com.parking_service.parking_service.common.web.FlexiblePayloadArgumentResolver;
import com.parking_service.parking_service.common.web.GlobalExceptionHandler;
import com.parking_service.parking_service.customer.CustomerMapper;
import com.parking_service.parking_service.customer.CustomerPortalController;
import com.parking_service.parking_service.customer.CustomerService;
import com.parking_service.parking_service.staff.StaffManagementController;
import com.parking_service.parking_service.staff.StaffService;
import com.parking_service.parking_service.systemconfig.SystemConfigController;
import com.parking_service.parking_service.systemconfig.SystemConfigService;
import jakarta.servlet.http.Cookie;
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
    StaffManagementController.class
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
    private CustomerService customerService;

    @MockitoBean
    private StaffService staffService;

    @Test
    void publicConfigIsAccessibleWithoutAuth() throws Exception {
        when(systemConfigService.getAllValues()).thenReturn(Map.of(
                "FEEDBACK_ATTACHMENT_MAX_SIZE_MB", "10",
                "DB_PASSWORD_SECRET", "hidden"));

        mockMvc.perform(get("/api/v1/public/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.FEEDBACK_ATTACHMENT_MAX_SIZE_MB").value("10"))
                .andExpect(jsonPath("$.DB_PASSWORD_SECRET").doesNotExist());
    }

    @Test
    void customerRealmRejectsStaffTokensAndAcceptsCustomerTokens() throws Exception {
        when(sessionService.getStaffSession("staff-tok"))
                .thenReturn(new RedisSessionService.StaffSessionData(1, "ADMIN"));
        when(sessionService.getCustomerIdByToken("staff-tok")).thenReturn(null);
        when(sessionService.getCustomerIdByToken("cust-tok")).thenReturn(42);
        when(customerService.getActivePortalProfile(42)).thenReturn(
                new CustomerMapper.CustomerProfileDto(42, "Anh", "anh@example.com", "", "", "ACTIVE"));

        mockMvc.perform(get("/api/v1/customer/profile"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/customer/profile")
                        .header("Authorization", "Bearer staff-tok"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/customer/profile")
                        .cookie(new Cookie("SP_CUST_AUTH", "cust-tok")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.customer.customerId").value(42));
    }

    @Test
    void staffEndpointsEnforceRbacAndFormEncodedPut() throws Exception {
        when(sessionService.getStaffSession("staff-tok"))
                .thenReturn(new RedisSessionService.StaffSessionData(3, "STAFF"));
        when(sessionService.getStaffSession("manager-tok"))
                .thenReturn(new RedisSessionService.StaffSessionData(2, "MANAGER"));
        when(sessionService.getStaffSession("admin-tok"))
                .thenReturn(new RedisSessionService.StaffSessionData(1, "ADMIN"));
        when(staffService.listStaffDirectory()).thenReturn(Map.of("success", true));

        mockMvc.perform(get("/api/v1/staff")
                        .header("Authorization", "Bearer staff-tok"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/staff")
                        .cookie(new Cookie("SP_AUTH", "admin-tok")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(put("/api/v1/system-config")
                        .header("Authorization", "Bearer manager-tok")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("key=FEEDBACK_ATTACHMENT_MAX_COUNT&value=5"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/system-config")
                        .header("Authorization", "Bearer admin-tok")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("key=FEEDBACK_ATTACHMENT_MAX_COUNT&value=8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
