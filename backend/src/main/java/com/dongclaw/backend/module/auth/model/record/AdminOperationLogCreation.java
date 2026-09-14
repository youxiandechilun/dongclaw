package com.dongclaw.backend.module.auth.model.record;

import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;

public record AdminOperationLogCreation(
        String publicId,
        Long administratorId,
        AdminOperationEventType eventType,
        AdminResourceType resourceType,
        String resourcePublicId,
        String businessCode,
        String requestId,
        String ipAddress) {
}
