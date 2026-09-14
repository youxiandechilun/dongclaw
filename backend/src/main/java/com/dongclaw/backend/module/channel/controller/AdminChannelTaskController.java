package com.dongclaw.backend.module.channel.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.service.task.ChannelTaskService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/chat-tasks")
public class AdminChannelTaskController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final ChannelTaskService taskService;

    public AdminChannelTaskController(ChannelTaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public ApiResponse<PageResult<ChannelResponses.TaskMetadata>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(taskService.page(query));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<ChannelResponses.TaskMetadata> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        return ApiResponse.success(taskService.detail(taskId));
    }
}
