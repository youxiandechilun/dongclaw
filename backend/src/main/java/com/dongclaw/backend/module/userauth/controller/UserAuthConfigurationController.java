package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationCreateRequest;
import com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationUpdateRequest;
import com.dongclaw.backend.module.userauth.model.response.LoginMethodCatalogResponse;
import com.dongclaw.backend.module.userauth.model.response.UserAuthConfigurationResponse;
import com.dongclaw.backend.module.userauth.service.UserAuthConfigurationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/user-auth")
public class UserAuthConfigurationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final UserAuthConfigurationService configurationService;

    public UserAuthConfigurationController(UserAuthConfigurationService configurationService) {
        this.configurationService = configurationService;
    }

    @GetMapping("/methods")
    public ApiResponse<LoginMethodCatalogResponse> methods() {
        return ApiResponse.success(configurationService.methods());
    }

    @GetMapping("/configurations")
    public ApiResponse<PageResult<UserAuthConfigurationResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(configurationService.page(query));
    }

    @PostMapping("/configurations")
    public ResponseEntity<ApiResponse<UserAuthConfigurationResponse>> create(
            @Valid @RequestBody UserAuthConfigurationCreateRequest request,
            HttpServletRequest servletRequest) {
        final UserAuthConfigurationResponse response = configurationService.create(
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/configurations/{configurationId}")
    public ApiResponse<UserAuthConfigurationResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId) {
        return ApiResponse.success(configurationService.detail(configurationId));
    }

    @PatchMapping("/configurations/{configurationId}")
    public ApiResponse<UserAuthConfigurationResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody UserAuthConfigurationUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.update(
                configurationId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/configurations/{configurationId}/validate")
    public ApiResponse<UserAuthConfigurationResponse> validateConfiguration(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.validate(
                configurationId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/configurations/{configurationId}/publish")
    public ApiResponse<UserAuthConfigurationResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(configurationService.publish(
                configurationId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/configurations/{configurationId}/restore-as-draft")
    public ResponseEntity<ApiResponse<UserAuthConfigurationResponse>> restoreAsDraft(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        final UserAuthConfigurationResponse response = configurationService.restoreAsDraft(
                configurationId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }
}
