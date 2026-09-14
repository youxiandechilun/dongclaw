package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest;
import com.dongclaw.backend.module.ai.model.request.model.AiModelUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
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
@RequestMapping("/api/admin/v1/models")
public class AiModelController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AiModelService modelService;

    public AiModelController(AiModelService modelService) {
        this.modelService = modelService;
    }

    @GetMapping
    public ApiResponse<PageResult<AiModelResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(modelService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AiModelResponse>> create(
            @Valid @RequestBody AiModelCreateRequest request,
            HttpServletRequest servletRequest) {
        final AiModelResponse response = modelService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{modelId}")
    public ApiResponse<AiModelResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String modelId) {
        return ApiResponse.success(modelService.detail(modelId));
    }

    @PatchMapping("/{modelId}")
    public ApiResponse<AiModelResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String modelId,
            @Valid @RequestBody AiModelUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(modelService.update(
                modelId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{modelId}/validate")
    public ApiResponse<AiModelResponse> validateModel(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String modelId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(modelService.validate(
                modelId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{modelId}/enable")
    public ApiResponse<AiModelResponse> enable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String modelId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(modelService.enable(
                modelId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{modelId}/disable")
    public ApiResponse<AiModelResponse> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String modelId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(modelService.disable(
                modelId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }
}
