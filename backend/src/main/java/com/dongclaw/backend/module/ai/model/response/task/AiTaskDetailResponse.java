package com.dongclaw.backend.module.ai.model.response.task;

import com.dongclaw.backend.module.ai.model.response.usage.AiUsageRecordResponse;

import java.util.List;

public record AiTaskDetailResponse(
        AiTaskResponse task,
        List<AiTaskStageResponse> stages,
        List<AiUsageRecordResponse> usageRecords) {
}
