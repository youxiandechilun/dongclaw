package com.dongclaw.backend.module.supportrequest.model;

import java.time.OffsetDateTime;

public final class ServiceRequestCommands {

    private ServiceRequestCommands() {
    }

    public record Create(
            String publicId, long userId, ServiceRequestEnums.Type requestType,
            ServiceRequestEnums.Source source, ServiceRequestEnums.Priority priority,
            String subject, String description, String relatedObjectType,
            String relatedObjectPublicId, OffsetDateTime deadlineAt,
            OffsetDateTime submittedAt, String idempotencyKeyHash,
            String requestFingerprint) {
    }
}
