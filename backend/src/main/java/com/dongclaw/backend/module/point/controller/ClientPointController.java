package com.dongclaw.backend.module.point.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.point.model.request.ClientPointFlowFilter;
import com.dongclaw.backend.module.point.model.request.ClientPointFlowQuery;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowResponse;
import com.dongclaw.backend.module.point.model.response.PointsBalanceResponse;
import com.dongclaw.backend.module.point.model.response.PointsOverviewResponse;
import com.dongclaw.backend.module.point.service.ClientPointService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/points")
public class ClientPointController {

    private final ClientPointService pointService;

    public ClientPointController(ClientPointService pointService) {
        this.pointService = pointService;
    }

    @GetMapping("/overview")
    public ApiResponse<PointsOverviewResponse> overview() {
        return ApiResponse.success(pointService.overview(RequestContext.user().userId()));
    }

    @GetMapping("/balance")
    public ApiResponse<PointsBalanceResponse> balance() {
        return ApiResponse.success(pointService.balance(RequestContext.user().userId()));
    }

    @GetMapping("/flows")
    public ApiResponse<PageResult<ClientPointFlowResponse>> flows(
            @Valid ClientPointFlowFilter filter) {
        final ClientPointFlowQuery scoped = new ClientPointFlowQuery(
                filter.pageNo(), filter.pageSize(), filter.type(), filter.createdFrom(),
                filter.createdTo(), RequestContext.user().userId());
        return ApiResponse.success(pointService.flows(scoped));
    }
}
