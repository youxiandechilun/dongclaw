package com.dongclaw.backend.module.auth.model.record;

import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;

import java.time.OffsetDateTime;

public record AdminOperationLogRecord(
        String publicId, String administratorPublicId,
        String administratorName, AdminOperationEventType eventType,
        AdminResourceType resourceType, String resourcePublicId,
        String businessCode, String requestId, String ipAddress,
        OffsetDateTime createdAt) {
}
