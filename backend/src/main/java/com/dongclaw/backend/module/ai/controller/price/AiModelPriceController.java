package com.dongclaw.backend.module.ai.controller.price;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceCreateRequest;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPricePageQuery;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.price.AiModelPriceResponse;
import com.dongclaw.backend.module.ai.service.price.AiModelPriceService;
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
@RequestMapping("/api/admin/v1/model-price-versions")
public class AiModelPriceController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AiModelPriceService priceService;

    public AiModelPriceController(AiModelPriceService priceService) {
        this.priceService = priceService;
    }

    @GetMapping
    public ApiResponse<PageResult<AiModelPriceResponse>> page(
            @Valid AiModelPricePageQuery query) {
        return ApiResponse.success(priceService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AiModelPriceResponse>> create(
            @Valid @RequestBody AiModelPriceCreateRequest request,
            HttpServletRequest servletRequest) {
        final AiModelPriceResponse response = priceService.create(
                request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{priceVersionId}")
    public ApiResponse<AiModelPriceResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String priceVersionId) {
        return ApiResponse.success(priceService.detail(priceVersionId));
    }

    @PatchMapping("/{priceVersionId}")
    public ApiResponse<AiModelPriceResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String priceVersionId,
            @Valid @RequestBody AiModelPriceUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(priceService.update(
                priceVersionId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{priceVersionId}/publish")
    public ApiResponse<AiModelPriceResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String priceVersionId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(priceService.publish(
                priceVersionId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{priceVersionId}/disable")
    public ApiResponse<AiModelPriceResponse> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String priceVersionId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(priceService.disable(
                priceVersionId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
