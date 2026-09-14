package com.dongclaw.backend.module.auth.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.model.request.AdminLoginRequest;
import com.dongclaw.backend.module.auth.model.response.AdminSessionResponse;
import com.dongclaw.backend.module.auth.service.AdminAuthenticationService;
import com.dongclaw.backend.module.auth.support.AdminRefreshCredentials;
import com.dongclaw.backend.module.auth.support.AdminSessionCookieManager;
import com.dongclaw.backend.module.auth.support.AdminSessionIssuance;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/auth")
public class AdminAuthController {

    private final AdminAuthenticationService adminAuthenticationService;
    private final AdminSessionCookieManager adminSessionCookieManager;

    public AdminAuthController(
            AdminAuthenticationService adminAuthenticationService,
            AdminSessionCookieManager adminSessionCookieManager) {
        this.adminAuthenticationService = adminAuthenticationService;
        this.adminSessionCookieManager = adminSessionCookieManager;
    }

    @PostMapping("/login")
    public ApiResponse<AdminSessionResponse> login(
            @Valid @RequestBody AdminLoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        final AdminSessionIssuance issuance = adminAuthenticationService.login(
                request,
                ClientIpResolver.resolve(servletRequest));
        adminSessionCookieManager.write(servletResponse, issuance, servletRequest.isSecure());
        return ApiResponse.success(issuance.response());
    }

    @PostMapping("/refresh")
    public ApiResponse<AdminSessionResponse> refresh(
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        final AdminRefreshCredentials credentials = adminSessionCookieManager.readRefreshCredentials(servletRequest);
        final AdminSessionIssuance issuance = adminAuthenticationService.refresh(
                credentials,
                ClientIpResolver.resolve(servletRequest));
        adminSessionCookieManager.write(servletResponse, issuance, servletRequest.isSecure());
        return ApiResponse.success(issuance.response());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        adminAuthenticationService.logout(RequestContext.administrator(), ClientIpResolver.resolve(request));
        adminSessionCookieManager.clear(response, request.isSecure());
        return ApiResponse.success(null);
    }

    @PostMapping("/logout-others")
    public ApiResponse<Void> logoutOtherSessions(HttpServletRequest request) {
        adminAuthenticationService.logoutOtherSessions(
                RequestContext.administrator(),
                ClientIpResolver.resolve(request));
        return ApiResponse.success(null);
    }

    @GetMapping("/me")
    public ApiResponse<AdminSessionResponse> currentAdministrator() {
        return ApiResponse.success(adminAuthenticationService.current(RequestContext.administrator()));
    }
}
