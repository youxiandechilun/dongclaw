package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.service.DevelopmentUserLoginService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/auth")
@ConditionalOnProperty(
        prefix = "dongclaw.development-login",
        name = "enabled",
        havingValue = "true")
public class DevelopmentAuthenticationController {

    private final DevelopmentUserLoginService developmentUserLoginService;

    public DevelopmentAuthenticationController(
            DevelopmentUserLoginService developmentUserLoginService) {
        this.developmentUserLoginService = developmentUserLoginService;
    }

    @PostMapping("/login/development")
    public ApiResponse<UserSessionResponse> login(HttpServletRequest request) {
        return ApiResponse.success(developmentUserLoginService.login(
                ClientIpResolver.resolve(request)));
    }
}
