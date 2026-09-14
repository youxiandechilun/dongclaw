package com.dongclaw.backend.module.channel.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.service.task.ChannelTaskService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/chat-channel-tasks")
public class ClientChannelTaskController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final ChannelTaskService taskService;

    public ClientChannelTaskController(ChannelTaskService taskService) {
        this.taskService = taskService;
    }

    @PatchMapping("/{taskId}")
    public ApiResponse<ChannelResponses.TaskMetadata> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @Valid @RequestBody ClientChannelRequests.TaskUpdate request) {
        return ApiResponse.success(taskService.update(RequestContext.user(), taskId, request));
    }
}
