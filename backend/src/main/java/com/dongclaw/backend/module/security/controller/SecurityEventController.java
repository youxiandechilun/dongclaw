package com.dongclaw.backend.module.security.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.security.model.response.SecurityLoginEventResponse;
import com.dongclaw.backend.module.security.model.response.SecurityRiskEventResponse;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/security")
public class SecurityEventController {

    private final SecurityEventService eventService;

    public SecurityEventController(SecurityEventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping("/login-events")
    public ApiResponse<PageResult<SecurityLoginEventResponse>> loginEvents(
            @Valid PageQuery query) {
        return ApiResponse.success(eventService.loginEvents(query));
    }

    @GetMapping("/risk-events")
    public ApiResponse<PageResult<SecurityRiskEventResponse>> riskEvents(
            @Valid PageQuery query) {
        return ApiResponse.success(eventService.riskEvents(query));
    }
}
