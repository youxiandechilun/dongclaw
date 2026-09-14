package com.dongclaw.backend.module.auth.support;

import com.dongclaw.backend.module.auth.model.response.AdminSessionResponse;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class AdminSessionCookieManagerTest {

    private final AdminSessionCookieManager cookieManager = new AdminSessionCookieManager();

    @Test
    void shouldWriteSecureRefreshAndCsrfCookies() {
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final AdminSessionResponse session = new AdminSessionResponse(
                "01K00000000000000000000000",
                "管理员",
                "access-token",
                OffsetDateTime.parse("2026-08-15T20:00:00+08:00"));

        cookieManager.write(response, new AdminSessionIssuance(session, "refresh-token", "csrf-token"), true);

        assertThat(response.getHeaders("Set-Cookie"))
                .anySatisfy(value -> assertThat(value)
                        .contains(AdminAuthPolicy.REFRESH_COOKIE_NAME + "=refresh-token")
                        .contains("Path=/api/admin/v1/auth")
                        .contains("Secure")
                        .contains("HttpOnly")
                        .contains("SameSite=Strict"))
                .anySatisfy(value -> assertThat(value)
                        .contains(AdminAuthPolicy.CSRF_COOKIE_NAME + "=csrf-token")
                        .contains("Path=/")
                        .contains("Secure")
                        .doesNotContain("HttpOnly")
                        .contains("SameSite=Strict"));
        assertThat(response.getHeader(AdminAuthPolicy.CSRF_HEADER_NAME)).isEqualTo("csrf-token");
    }

    @Test
    void shouldWriteDevelopmentCookiesWithoutSecureFlag() {
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final AdminSessionResponse session = new AdminSessionResponse(
                "01K00000000000000000000000",
                "管理员",
                "access-token",
                OffsetDateTime.parse("2026-08-15T20:00:00+08:00"));

        cookieManager.write(response, new AdminSessionIssuance(session, "refresh-token", "csrf-token"), false);

        assertThat(response.getHeaders("Set-Cookie"))
                .allSatisfy(value -> assertThat(value).doesNotContain("Secure"));
    }

    @Test
    void shouldReadRefreshCredentialsFromCookieAndHeader() {
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
                new Cookie(AdminAuthPolicy.REFRESH_COOKIE_NAME, "refresh-token"),
                new Cookie(AdminAuthPolicy.CSRF_COOKIE_NAME, "csrf-token"));
        request.addHeader(AdminAuthPolicy.CSRF_HEADER_NAME, "csrf-token");

        final AdminRefreshCredentials credentials = cookieManager.readRefreshCredentials(request);

        assertThat(credentials.refreshToken()).isEqualTo("refresh-token");
        assertThat(credentials.csrfCookieToken()).isEqualTo("csrf-token");
        assertThat(credentials.csrfHeaderToken()).isEqualTo("csrf-token");
    }
}
