package com.dongclaw.backend.module.auth.controller;

import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.module.auth.model.response.AdminSessionResponse;
import com.dongclaw.backend.module.auth.service.AdminAuthenticationService;
import com.dongclaw.backend.module.auth.support.AdminAuthPolicy;
import com.dongclaw.backend.module.auth.support.AdminRefreshCredentials;
import com.dongclaw.backend.module.auth.support.AdminSessionCookieManager;
import com.dongclaw.backend.module.auth.support.AdminSessionIssuance;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminAuthControllerTest {

    private static final String ADMIN_PUBLIC_ID = "01K00000000000000000000000";
    private static final OffsetDateTime EXPIRES_AT = OffsetDateTime.parse("2026-08-15T20:00:00+08:00");

    @Mock
    private AdminAuthenticationService adminAuthenticationService;

    private MockMvc mockMvc;
    private AdminPrincipal principal;
    private AdminSessionIssuance issuance;

    @BeforeEach
    void setUp() {
        final AdminSessionResponse session = new AdminSessionResponse(
                ADMIN_PUBLIC_ID,
                "管理员",
                "access-token",
                EXPIRES_AT);
        issuance = new AdminSessionIssuance(session, "refresh-token", "csrf-token");
        principal = new AdminPrincipal(
                11L,
                21L,
                ADMIN_PUBLIC_ID,
                "管理员",
                "access-token",
                EXPIRES_AT);
        final AdminAuthController controller = new AdminAuthController(
                adminAuthenticationService,
                new AdminSessionCookieManager());
        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldLoginAndWriteSessionCookies() throws Exception {
        when(adminAuthenticationService.login(any(), eq("127.0.0.1"))).thenReturn(issuance);

        mockMvc.perform(post("/api/admin/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"password-123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                .andExpect(jsonPath("$.data.administratorId").value(ADMIN_PUBLIC_ID))
                .andExpect(jsonPath("$.data.accessToken").value("access-token"))
                .andExpect(header().string(AdminAuthPolicy.CSRF_HEADER_NAME, "csrf-token"))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")));
    }

    @Test
    void shouldRejectInvalidLoginRequestBeforeServiceCall() throws Exception {
        mockMvc.perform(post("/api/admin/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void shouldRefreshAndRotateCookies() throws Exception {
        when(adminAuthenticationService.refresh(any(AdminRefreshCredentials.class), eq("127.0.0.1")))
                .thenReturn(issuance);

        mockMvc.perform(post("/api/admin/v1/auth/refresh")
                        .cookie(
                                new Cookie(AdminAuthPolicy.REFRESH_COOKIE_NAME, "old-refresh"),
                                new Cookie(AdminAuthPolicy.CSRF_COOKIE_NAME, "old-csrf"))
                        .header(AdminAuthPolicy.CSRF_HEADER_NAME, "old-csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("access-token"))
                .andExpect(header().string(AdminAuthPolicy.CSRF_HEADER_NAME, "csrf-token"));
    }

    @Test
    void shouldLogoutCurrentSessionAndExpireCookies() throws Exception {
        RequestContext.bindAdministrator(principal);
        org.mockito.Mockito.doNothing()
                .when(adminAuthenticationService)
                .logout(principal, "127.0.0.1");

        mockMvc.perform(post("/api/admin/v1/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        verify(adminAuthenticationService).logout(principal, "127.0.0.1");
    }

    @Test
    void shouldLogoutOtherSessions() throws Exception {
        RequestContext.bindAdministrator(principal);

        mockMvc.perform(post("/api/admin/v1/auth/logout-others"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"));

        verify(adminAuthenticationService).logoutOtherSessions(principal, "127.0.0.1");
    }

    @Test
    void shouldReturnCurrentAdministrator() throws Exception {
        RequestContext.bindAdministrator(principal);
        when(adminAuthenticationService.current(principal)).thenReturn(issuance.response());

        mockMvc.perform(get("/api/admin/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.administratorId").value(ADMIN_PUBLIC_ID))
                .andExpect(jsonPath("$.data.displayName").value("管理员"));
    }
}
