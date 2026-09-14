package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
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
@RequestMapping("/api/admin/v1/scene-routes")
public class AiSceneRouteController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AiSceneRouteService routeService;

    public AiSceneRouteController(AiSceneRouteService routeService) {
        this.routeService = routeService;
    }

    @GetMapping
    public ApiResponse<PageResult<AiSceneRouteResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(routeService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AiSceneRouteResponse>> create(
            @Valid @RequestBody AiSceneRouteCreateRequest request,
            HttpServletRequest servletRequest) {
        final AiSceneRouteResponse response = routeService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{routeId}")
    public ApiResponse<AiSceneRouteResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String routeId) {
        return ApiResponse.success(routeService.detail(routeId));
    }

    @PatchMapping("/{routeId}")
    public ApiResponse<AiSceneRouteResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String routeId,
            @Valid @RequestBody AiSceneRouteUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(routeService.update(
                routeId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{routeId}/publish")
    public ApiResponse<AiSceneRouteResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String routeId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(routeService.publish(
                routeId, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest)));
    }
}
