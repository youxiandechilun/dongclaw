package com.dongclaw.backend.module.dashboard.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.dashboard.model.DashboardModels;
import com.dongclaw.backend.module.dashboard.model.enums.DashboardRange;
import com.dongclaw.backend.module.dashboard.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ApiResponse<DashboardModels.Summary> summary() {
        return ApiResponse.success(dashboardService.summary());
    }

    @GetMapping("/business-trends")
    public ApiResponse<List<DashboardModels.BusinessTrend>> businessTrends(
            @RequestParam(name = "range", defaultValue = "LAST_7_DAYS") DashboardRange range) {
        return ApiResponse.success(dashboardService.businessTrends(range));
    }

    @GetMapping("/user-task-trends")
    public ApiResponse<List<DashboardModels.UserTaskTrend>> userTaskTrends(
            @RequestParam(name = "range", defaultValue = "LAST_7_DAYS") DashboardRange range) {
        return ApiResponse.success(dashboardService.userTaskTrends(range));
    }

    @GetMapping("/official-assistant-ranking")
    public ApiResponse<List<DashboardModels.AssistantRanking>> officialAssistantRanking() {
        return ApiResponse.success(dashboardService.officialAssistantRanking());
    }

    @GetMapping("/custom-assistant-metrics")
    public ApiResponse<List<DashboardModels.CustomAssistantMetric>> customAssistantMetrics() {
        return ApiResponse.success(dashboardService.customAssistantMetrics());
    }
}
