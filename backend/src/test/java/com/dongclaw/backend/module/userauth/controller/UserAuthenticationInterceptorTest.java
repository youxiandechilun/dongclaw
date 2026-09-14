package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.userauth.service.UserAuthenticationService;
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
class UserAuthenticationInterceptorTest {

    @Mock
    private UserAuthenticationService userAuthenticationService;

    @AfterEach
    void clearContext() {
        RequestContext.bindUser(null);
    }

    @Test
    void shouldAuthenticateBearerTokenAndBindUser() {
        final UserPrincipal principal = new UserPrincipal(
                31L,
                41L,
                "01K00000000000000000000001",
                "01K00000000000000000000002",
                OffsetDateTime.now().plusMinutes(5));
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer user-access-token");
        when(userAuthenticationService.authenticateAccessToken("user-access-token"))
                .thenReturn(principal);
        final UserAuthenticationInterceptor interceptor =
                new UserAuthenticationInterceptor(userAuthenticationService);

        final boolean accepted = interceptor.preHandle(
                request,
                new MockHttpServletResponse(),
                new Object());

        assertThat(accepted).isTrue();
        assertThat(RequestContext.user()).isEqualTo(principal);
        verify(userAuthenticationService).authenticateAccessToken("user-access-token");
    }
}
