package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.model.response.UserProfileResponse;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.service.DevelopmentUserLoginService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DevelopmentAuthenticationControllerTest {

    @Mock
    private DevelopmentUserLoginService developmentUserLoginService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        final UserProfileResponse profile = new UserProfileResponse(
                "01K00000000000000000000003",
                "dongclaw 开发示例用户",
                "139****0001",
                null,
                UserStatus.ACTIVE,
                true,
                false);
        final UserSessionResponse session = new UserSessionResponse(
                "development-access-token",
                "development-refresh-token",
                OffsetDateTime.parse("2026-08-17T10:00:00+08:00"),
                profile);
        when(developmentUserLoginService.login("127.0.0.1")).thenReturn(session);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new DevelopmentAuthenticationController(
                        developmentUserLoginService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldReturnRealDevelopmentUserSession() throws Exception {
        mockMvc.perform(post("/api/client/v1/auth/login/development"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                .andExpect(jsonPath("$.data.accessToken").value(
                        "development-access-token"))
                .andExpect(jsonPath("$.data.profile.nickname").value(
                        "dongclaw 开发示例用户"))
                .andExpect(jsonPath("$.data.profile.profileCompleted").value(true));
    }
}
