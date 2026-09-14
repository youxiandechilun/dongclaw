package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.userauth.model.response.LoginMethodCatalogResponse;
import com.dongclaw.backend.module.userauth.service.UserAuthConfigurationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/auth/login-methods")
public class ClientLoginMethodController {

    private final UserAuthConfigurationService configurationService;

    public ClientLoginMethodController(UserAuthConfigurationService configurationService) {
        this.configurationService = configurationService;
    }

    @GetMapping
    public ApiResponse<LoginMethodCatalogResponse> methods() {
        return ApiResponse.success(configurationService.methods());
    }
}
