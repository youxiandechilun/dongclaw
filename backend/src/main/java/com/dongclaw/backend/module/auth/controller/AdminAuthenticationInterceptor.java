package com.dongclaw.backend.module.auth.controller;

import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.service.AdminAuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AdminAuthenticationInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AdminAuthenticationService adminAuthenticationService;

    public AdminAuthenticationInterceptor(AdminAuthenticationService adminAuthenticationService) {
        this.adminAuthenticationService = adminAuthenticationService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equals(request.getMethod())) {
            return true;
        }
        final String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        final String accessToken = authorization != null && authorization.startsWith(BEARER_PREFIX)
                ? authorization.substring(BEARER_PREFIX.length()).trim()
                : null;
        final AdminPrincipal principal = adminAuthenticationService.authenticateAccessToken(accessToken);
        RequestContext.bindAdministrator(principal);
        return true;
    }
}
