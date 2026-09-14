package com.dongclaw.backend.module.ai.integration.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationCreateRequest;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationResultResponse;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationSummaryResponse;
import com.dongclaw.backend.module.ai.integration.model.AiProviderDefinitionResponse;
import com.dongclaw.backend.module.ai.integration.service.AiIntegrationService;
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

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/admin/v1/ai-integrations")
public class AiIntegrationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AiIntegrationService integrationService;

    public AiIntegrationController(AiIntegrationService integrationService) {
        this.integrationService = integrationService;
    }

    @GetMapping("/providers")
    public ApiResponse<List<AiProviderDefinitionResponse>> providers() {
        return ApiResponse.success(integrationService.providers());
    }

    @GetMapping
    public ApiResponse<List<AiIntegrationSummaryResponse>> integrations() {
        return ApiResponse.success(integrationService.integrations());
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AiIntegrationResultResponse>> create(
            @Valid @RequestBody AiIntegrationCreateRequest request,
            HttpServletRequest servletRequest) {
        final AiIntegrationResultResponse response = integrationService.create(
                request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @PostMapping("/{integrationId}/synchronize")
    public ApiResponse<AiIntegrationResultResponse> synchronize(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String integrationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(integrationService.synchronize(
                integrationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
