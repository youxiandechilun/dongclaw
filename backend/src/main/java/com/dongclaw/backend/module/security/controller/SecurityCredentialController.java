package com.dongclaw.backend.module.security.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialPageQuery;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialRotateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/security/credentials")
public class SecurityCredentialController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final SecurityCredentialService securityCredentialService;

    public SecurityCredentialController(SecurityCredentialService securityCredentialService) {
        this.securityCredentialService = securityCredentialService;
    }

    @GetMapping
    public ApiResponse<PageResult<SecurityCredentialResponse>> page(
            @Valid SecurityCredentialPageQuery query) {
        return ApiResponse.success(securityCredentialService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SecurityCredentialResponse>> create(
            @Valid @RequestBody SecurityCredentialCreateRequest request,
            HttpServletRequest servletRequest) {
        final SecurityCredentialResponse response = securityCredentialService.create(
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @PostMapping("/{credentialId}/rotations")
    public ResponseEntity<ApiResponse<SecurityCredentialResponse>> rotate(
            @PathVariable
            @Pattern(regexp = PUBLIC_ID_PATTERN, message = "凭据编号格式错误")
            String credentialId,
            @Valid @RequestBody SecurityCredentialRotateRequest request,
            HttpServletRequest servletRequest) {
        final SecurityCredentialResponse response = securityCredentialService.rotate(
                credentialId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }
}
