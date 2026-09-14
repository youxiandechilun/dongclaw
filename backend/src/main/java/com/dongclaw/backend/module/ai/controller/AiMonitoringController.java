package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.ai.model.request.monitoring.AiCostStatisticsQuery;
import com.dongclaw.backend.module.ai.model.response.monitoring.AiCostStatisticsResponse;
import com.dongclaw.backend.module.ai.model.response.monitoring.AiMonitoringSummaryResponse;
import com.dongclaw.backend.module.ai.service.monitoring.AiMonitoringService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1")
public class AiMonitoringController {

    private final AiMonitoringService monitoringService;

    public AiMonitoringController(AiMonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }

    @GetMapping("/usage-cost-statistics")
    public ApiResponse<AiCostStatisticsResponse> costStatistics(
            @Valid AiCostStatisticsQuery query) {
        return ApiResponse.success(monitoringService.costStatistics(query));
    }

    @GetMapping("/ai-service-monitoring/summary")
    public ApiResponse<AiMonitoringSummaryResponse> summary() {
        return ApiResponse.success(monitoringService.summary());
    }
}
