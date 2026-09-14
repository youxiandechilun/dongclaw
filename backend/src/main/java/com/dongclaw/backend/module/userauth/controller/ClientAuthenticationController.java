package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.userauth.model.request.CompleteRegistrationRequest;
import com.dongclaw.backend.module.userauth.model.request.PhoneLoginRequest;
import com.dongclaw.backend.module.userauth.model.request.RefreshUserSessionRequest;
import com.dongclaw.backend.module.userauth.model.response.UserProfileResponse;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.service.UserAuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/auth")
public class ClientAuthenticationController {

    private final UserAuthenticationService userAuthenticationService;

    public ClientAuthenticationController(UserAuthenticationService userAuthenticationService) {
        this.userAuthenticationService = userAuthenticationService;
    }

    @PostMapping("/login/phone")
    public ApiResponse<UserSessionResponse> loginByPhone(
            @Valid @RequestBody PhoneLoginRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(userAuthenticationService.loginByPhone(
                request,
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/refresh")
    public ApiResponse<UserSessionResponse> refresh(
            @Valid @RequestBody RefreshUserSessionRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(userAuthenticationService.refresh(
                request,
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        userAuthenticationService.logout(RequestContext.user());
        return ApiResponse.success(null);
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> currentUser() {
        return ApiResponse.success(userAuthenticationService.current(RequestContext.user()));
    }

    @PostMapping("/registration/profile")
    public ApiResponse<UserProfileResponse> completeRegistration(
            @Valid @RequestBody CompleteRegistrationRequest request) {
        return ApiResponse.success(userAuthenticationService.completeRegistration(
                RequestContext.user(),
                request));
    }
}
