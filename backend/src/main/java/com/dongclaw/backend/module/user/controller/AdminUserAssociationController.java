package com.dongclaw.backend.module.user.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskResponse;
import com.dongclaw.backend.module.user.model.response.UserCustomAssistantSummaryResponse;
import com.dongclaw.backend.module.user.service.AdminUserAssociationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/users/{userId}")
public class AdminUserAssociationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AdminUserAssociationService associationService;

    public AdminUserAssociationController(AdminUserAssociationService associationService) {
        this.associationService = associationService;
    }

    @GetMapping("/ai-tasks")
    public ApiResponse<PageResult<AiTaskResponse>> tasks(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String userId,
            @Valid AiTaskPageQuery query) {
        return ApiResponse.success(associationService.tasks(userId, query));
    }

    @GetMapping("/custom-assistant-summary")
    public ApiResponse<UserCustomAssistantSummaryResponse> customAssistantSummary(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String userId) {
        return ApiResponse.success(associationService.customAssistantSummary(userId));
    }
}
