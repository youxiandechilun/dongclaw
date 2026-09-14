package com.dongclaw.backend.module.assistant.model.manifest;

import java.time.OffsetDateTime;

public record OfficialAssistantManifestCreation(
        String publicId,
        long manifestVersion,
        OfficialAssistantManifestStatus status,
        OfficialAssistantManifestOperation operationType,
        Long rollbackSourceManifestId,
        String idempotencyKeyHash,
        String requestFingerprint,
        long publishedBy,
        OffsetDateTime publishedAt) {
}
