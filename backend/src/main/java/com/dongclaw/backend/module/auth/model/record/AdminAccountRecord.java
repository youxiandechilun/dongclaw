package com.dongclaw.backend.module.auth.model.record;

import com.dongclaw.backend.module.auth.model.enums.AdminStatus;

import java.time.OffsetDateTime;

public record AdminAccountRecord(
        long id,
        String publicId,
        String username,
        String passwordHash,
        String displayName,
        AdminStatus status,
        long failedLoginCount,
        OffsetDateTime lockedUntil,
        OffsetDateTime lastLoginAt,
        long version) {
}
