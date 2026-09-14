package com.dongclaw.backend.module.auth.model.response;

import java.time.OffsetDateTime;

public record AdminOperationLogResponse(
        OffsetDateTime operatedAt,
        String object,
        String before,
        String after,
        String reason,
        String loginIp,
        String result,
        String requestId,
        String configurationVersion) {
}
