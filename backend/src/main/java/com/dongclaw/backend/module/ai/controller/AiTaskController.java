package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPointRefundRequest;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskDetailResponse;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskPointRefundResponse;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskResponse;
import com.dongclaw.backend.module.ai.service.task.AiTaskService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/ai-tasks")
public class AiTaskController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AiTaskService taskService;

    public AiTaskController(AiTaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public ApiResponse<PageResult<AiTaskResponse>> page(@Valid AiTaskPageQuery query) {
        return ApiResponse.success(taskService.page(query));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<AiTaskDetailResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        return ApiResponse.success(taskService.detail(taskId));
    }

    @PostMapping("/{taskId}/retries")
    public ApiResponse<AiTaskResponse> retry(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(taskService.retry(
                taskId, idempotencyKey, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{taskId}/point-refunds")
    public ApiResponse<AiTaskPointRefundResponse> refundPoints(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @Valid @RequestBody AiTaskPointRefundRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(taskService.refundPoints(
                taskId, request, idempotencyKey, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
