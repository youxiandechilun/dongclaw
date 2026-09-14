package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.model.response.UserProfileResponse;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.service.UserAuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ClientAuthenticationControllerTest {

    private static final String USER_PUBLIC_ID = "01K00000000000000000000001";
    private static final OffsetDateTime EXPIRES_AT =
            OffsetDateTime.parse("2026-08-15T22:00:00+08:00");

    @Mock
    private UserAuthenticationService userAuthenticationService;

    private MockMvc mockMvc;
    private UserPrincipal principal;
    private UserProfileResponse profile;
    private UserSessionResponse session;

    @BeforeEach
    void setUp() {
        principal = new UserPrincipal(
                31L,
                41L,
                USER_PUBLIC_ID,
                "01K00000000000000000000002",
                EXPIRES_AT);
        profile = new UserProfileResponse(
                USER_PUBLIC_ID,
                "dong虾用户",
                "138****8000",
                null,
                UserStatus.ACTIVE,
                true,
                false);
        session = new UserSessionResponse(
                "user-access-token",
                "user-refresh-token",
                EXPIRES_AT,
                profile);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ClientAuthenticationController(userAuthenticationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldLoginByPhoneUsingClientContract() throws Exception {
        when(userAuthenticationService.loginByPhone(any(), eq("127.0.0.1")))
                .thenReturn(session);

        mockMvc.perform(post("/api/client/v1/auth/login/phone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber":"13800138000",
                                  "verificationCode":"123456",
                                  "acceptedAgreementVersions":["privacy-2026-08"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                .andExpect(jsonPath("$.data.accessToken").value("user-access-token"))
                .andExpect(jsonPath("$.data.refreshToken").value("user-refresh-token"))
                .andExpect(jsonPath("$.data.profile.userId").value(USER_PUBLIC_ID));
    }

    @Test
    void shouldRefreshSession() throws Exception {
        when(userAuthenticationService.refresh(any(), eq("127.0.0.1")))
                .thenReturn(session);

        mockMvc.perform(post("/api/client/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"old-refresh-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("user-access-token"));
    }

    @Test
    void shouldReturnCurrentUserAndLogout() throws Exception {
        RequestContext.bindUser(principal);
        when(userAuthenticationService.current(principal)).thenReturn(profile);

        mockMvc.perform(get("/api/client/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(USER_PUBLIC_ID));

        RequestContext.bindUser(principal);
        mockMvc.perform(post("/api/client/v1/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"));

        verify(userAuthenticationService).logout(principal);
    }

    @Test
    void shouldCompleteRegistrationProfile() throws Exception {
        RequestContext.bindUser(principal);
        when(userAuthenticationService.completeRegistration(eq(principal), any()))
                .thenReturn(profile);

        mockMvc.perform(post("/api/client/v1/auth/registration/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"dong虾用户\",\"avatarResourceId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profileCompleted").value(true));
    }
}
