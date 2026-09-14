package com.dongclaw.backend.module.auth.support;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AdminSessionCookieManager {

    public AdminRefreshCredentials readRefreshCredentials(HttpServletRequest request) {
        return new AdminRefreshCredentials(
                cookieValue(request, AdminAuthPolicy.REFRESH_COOKIE_NAME),
                cookieValue(request, AdminAuthPolicy.CSRF_COOKIE_NAME),
                request.getHeader(AdminAuthPolicy.CSRF_HEADER_NAME));
    }

    public void write(HttpServletResponse response, AdminSessionIssuance issuance, boolean secure) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie(issuance.refreshToken(), secure).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, csrfCookie(issuance.csrfToken(), secure).toString());
        response.setHeader(AdminAuthPolicy.CSRF_HEADER_NAME, issuance.csrfToken());
    }

    public void clear(HttpServletResponse response, boolean secure) {
        response.addHeader(HttpHeaders.SET_COOKIE, expiredRefreshCookie(secure).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, expiredCsrfCookie(secure).toString());
    }

    private String cookieValue(HttpServletRequest request, String name) {
        final Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private ResponseCookie refreshCookie(String value, boolean secure) {
        return ResponseCookie.from(AdminAuthPolicy.REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api/admin/v1/auth")
                .maxAge(AdminAuthPolicy.REFRESH_TOKEN_LIFETIME)
                .build();
    }

    private ResponseCookie csrfCookie(String value, boolean secure) {
        return ResponseCookie.from(AdminAuthPolicy.CSRF_COOKIE_NAME, value)
                .httpOnly(false)
                .secure(secure)
                .sameSite("Strict")
                .path("/")
                .maxAge(AdminAuthPolicy.REFRESH_TOKEN_LIFETIME)
                .build();
    }

    private ResponseCookie expiredRefreshCookie(boolean secure) {
        return ResponseCookie.from(AdminAuthPolicy.REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api/admin/v1/auth")
                .maxAge(0)
                .build();
    }

    private ResponseCookie expiredCsrfCookie(boolean secure) {
        return ResponseCookie.from(AdminAuthPolicy.CSRF_COOKIE_NAME, "")
                .httpOnly(false)
                .secure(secure)
                .sameSite("Strict")
                .path("/")
                .maxAge(0)
                .build();
    }
}
