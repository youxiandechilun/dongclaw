package com.dongclaw.backend.module.system.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.system.model.HealthStatus;
import com.dongclaw.backend.module.system.service.SystemStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final SystemStatusService statusService;

    public HealthController(SystemStatusService statusService) {
        this.statusService = statusService;
    }

    @GetMapping
    public ApiResponse<HealthStatus> health() {
        return ApiResponse.success(statusService.readiness());
    }
}
