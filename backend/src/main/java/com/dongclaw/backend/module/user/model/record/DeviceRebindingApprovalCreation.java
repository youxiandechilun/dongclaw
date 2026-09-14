package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.DeviceRebindingApprovalStatus;

import java.time.OffsetDateTime;

public record DeviceRebindingApprovalCreation(
        String publicId,
        long userId,
        long sourceBindingId,
        long administratorId,
        DeviceRebindingApprovalStatus status,
        String reason,
        OffsetDateTime expiresAt) {
}
