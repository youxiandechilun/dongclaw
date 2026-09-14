package com.dongclaw.backend.module.ai.model.request.task;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AiTaskPageQuery(
        @NotNull @Min(1) Integer pageNo,
        @Min(1) @Max(100) Integer pageSize,
        AiTaskStatus status,
        @Size(max = 64) String taskType,
        @Size(max = 128) String keyword) {

    public AiTaskPageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
        if (taskType != null) {
            taskType = taskType.strip();
        }
        if (keyword != null) {
            keyword = keyword.strip();
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
