package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.connection.AiConnectionResponse;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import com.dongclaw.backend.module.ai.service.monitoring.AiConnectionSynchronizationService;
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
@RequestMapping("/api/admin/v1/ai-service-connections")
public class AiConnectionController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AiConnectionService connectionService;
    private final AiConnectionSynchronizationService synchronizationService;

    public AiConnectionController(
            AiConnectionService connectionService,
            AiConnectionSynchronizationService synchronizationService) {
        this.connectionService = connectionService;
        this.synchronizationService = synchronizationService;
    }

    @GetMapping
    public ApiResponse<PageResult<AiConnectionResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(connectionService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AiConnectionResponse>> create(
            @Valid @RequestBody AiConnectionCreateRequest request,
            HttpServletRequest servletRequest) {
        final AiConnectionResponse response = connectionService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{configurationId}")
    public ApiResponse<AiConnectionResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId) {
        return ApiResponse.success(connectionService.detail(configurationId));
    }

    @PatchMapping("/{configurationId}")
    public ApiResponse<AiConnectionResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody AiConnectionUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(connectionService.update(
                configurationId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/validate")
    public ApiResponse<AiConnectionResponse> validateConnection(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(connectionService.validate(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/publish")
    public ApiResponse<AiConnectionResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(connectionService.publish(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/disable")
    public ApiResponse<AiConnectionResponse> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(connectionService.disable(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/restore-as-draft")
    public ResponseEntity<ApiResponse<AiConnectionResponse>> restore(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        final AiConnectionResponse response = connectionService.restoreAsDraft(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @PostMapping("/{connectionId}/synchronize")
    public ApiResponse<Void> synchronize(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String connectionId) {
        synchronizationService.synchronize(connectionId);
        return ApiResponse.success(null);
    }
}
