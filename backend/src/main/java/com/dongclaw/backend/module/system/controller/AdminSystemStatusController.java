package com.dongclaw.backend.module.system.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.system.model.SystemStatusResponse;
import com.dongclaw.backend.module.system.service.SystemStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/v1/system")
public class AdminSystemStatusController {

    private final SystemStatusService statusService;

    public AdminSystemStatusController(SystemStatusService statusService) {
        this.statusService = statusService;
    }

    @GetMapping("/status")
    public ApiResponse<List<SystemStatusResponse>> status() {
        return ApiResponse.success(statusService.status());
    }
}
