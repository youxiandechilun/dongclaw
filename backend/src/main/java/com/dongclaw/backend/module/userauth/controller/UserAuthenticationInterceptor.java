package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.userauth.service.UserAuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class UserAuthenticationInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String AGREEMENT_PATH_PREFIX = "/api/client/v1/agreements/";

    private final UserAuthenticationService userAuthenticationService;

    public UserAuthenticationInterceptor(UserAuthenticationService userAuthenticationService) {
        this.userAuthenticationService = userAuthenticationService;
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
        if (accessToken == null && permitsAnonymousAgreementRead(request)) {
            return true;
        }
        final UserPrincipal principal = userAuthenticationService.authenticateAccessToken(accessToken);
        RequestContext.bindUser(principal);
        return true;
    }

    private boolean permitsAnonymousAgreementRead(HttpServletRequest request) {
        return "GET".equals(request.getMethod())
                && request.getServletPath().startsWith(AGREEMENT_PATH_PREFIX);
    }
}
