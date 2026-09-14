package com.dongclaw.backend.module.auth.controller;

import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.service.AdminAuthenticationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAuthenticationInterceptorTest {

    @Mock
    private AdminAuthenticationService adminAuthenticationService;

    @AfterEach
    void clearContext() {
        RequestContext.bindAdministrator(null);
    }

    @Test
    void shouldAuthenticateBearerTokenAndBindPrincipal() {
        final AdminPrincipal principal = new AdminPrincipal(
                11L,
                21L,
                "01K00000000000000000000000",
                "管理员",
                "access-token",
                OffsetDateTime.now().plusMinutes(5));
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer access-token");
        when(adminAuthenticationService.authenticateAccessToken("access-token")).thenReturn(principal);
        final AdminAuthenticationInterceptor interceptor =
                new AdminAuthenticationInterceptor(adminAuthenticationService);

        final boolean accepted = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(accepted).isTrue();
        assertThat(RequestContext.administrator()).isEqualTo(principal);
        verify(adminAuthenticationService).authenticateAccessToken("access-token");
    }
}
