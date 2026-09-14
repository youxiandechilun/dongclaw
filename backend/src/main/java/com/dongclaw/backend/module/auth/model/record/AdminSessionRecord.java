package com.dongclaw.backend.module.auth.model.record;

import com.dongclaw.backend.module.auth.model.enums.AdminStatus;

import java.time.OffsetDateTime;

public record AdminSessionRecord(
        long sessionId,
        String sessionPublicId,
        long administratorId,
        String administratorPublicId,
        String displayName,
        AdminStatus administratorStatus,
        String csrfTokenHash,
        OffsetDateTime accessExpiresAt,
        OffsetDateTime refreshExpiresAt,
        OffsetDateTime revokedAt) {
}
