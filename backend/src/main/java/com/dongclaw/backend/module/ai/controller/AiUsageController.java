package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.ai.model.request.usage.AiUsagePageQuery;
import com.dongclaw.backend.module.ai.model.response.usage.AiUsageRecordResponse;
import com.dongclaw.backend.module.ai.service.usage.AiUsageService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/ai-service-usage-records")
public class AiUsageController {

    private final AiUsageService usageService;

    public AiUsageController(AiUsageService usageService) {
        this.usageService = usageService;
    }

    @GetMapping
    public ApiResponse<PageResult<AiUsageRecordResponse>> page(
            @Valid AiUsagePageQuery query) {
        return ApiResponse.success(usageService.page(query));
    }
}
