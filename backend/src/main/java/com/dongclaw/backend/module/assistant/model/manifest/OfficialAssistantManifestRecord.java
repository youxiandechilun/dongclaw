package com.dongclaw.backend.module.assistant.model.manifest;

import java.time.OffsetDateTime;

public record OfficialAssistantManifestRecord(
        long id,
        String publicId,
        long manifestVersion,
        OfficialAssistantManifestStatus status,
        OfficialAssistantManifestOperation operationType,
        Long rollbackSourceManifestId,
        String rollbackSourcePublicId,
        String idempotencyKeyHash,
        String requestFingerprint,
        long publishedBy,
        OffsetDateTime publishedAt,
        long assistantCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
