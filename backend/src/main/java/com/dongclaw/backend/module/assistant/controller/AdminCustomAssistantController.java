package com.dongclaw.backend.module.assistant.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.assistant.model.request.custom.CustomAssistantCreationSettingsUpdateRequest;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantCreationSettingsResponse;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantMetricResponse;
import com.dongclaw.backend.module.assistant.service.custom.CustomAssistantCreationSettingsService;
import com.dongclaw.backend.module.assistant.service.custom.metrics.CustomAssistantMetricsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/v1/custom-assistants")
public class AdminCustomAssistantController {

    private final CustomAssistantCreationSettingsService settingsService;
    private final CustomAssistantMetricsService metricsService;

    public AdminCustomAssistantController(
            CustomAssistantCreationSettingsService settingsService,
            CustomAssistantMetricsService metricsService) {
        this.settingsService = settingsService;
        this.metricsService = metricsService;
    }

    @GetMapping("/metrics")
    public ApiResponse<List<CustomAssistantMetricResponse>> metrics() {
        return ApiResponse.success(metricsService.metrics());
    }

    @GetMapping("/creation-settings")
    public ApiResponse<CustomAssistantCreationSettingsResponse> settings() {
        return ApiResponse.success(settingsService.settings());
    }

    @PatchMapping("/creation-settings")
    public ApiResponse<CustomAssistantCreationSettingsResponse> updateSettings(
            @Valid @RequestBody CustomAssistantCreationSettingsUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(settingsService.update(
                request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
