package com.dongclaw.backend.module.point.model.response;

import java.time.OffsetDateTime;

public record ClientPointFlowResponse(
        String flowId,
        ClientPointFlowType type,
        String description,
        String changedPoints,
        String balanceAfter,
        String orderNumber,
        String assistantName,
        String assistantAvatarUrl,
        OffsetDateTime createdAt) {
}
