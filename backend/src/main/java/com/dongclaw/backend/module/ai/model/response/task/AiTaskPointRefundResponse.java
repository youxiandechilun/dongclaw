package com.dongclaw.backend.module.ai.model.response.task;

import java.time.OffsetDateTime;

public record AiTaskPointRefundResponse(
        String refundId,
        String taskId,
        String points,
        String reason,
        String pointTransactionId,
        OffsetDateTime createdAt) {
}
