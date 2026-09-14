package com.dongclaw.backend.module.user.model.response;

import com.dongclaw.backend.module.user.model.enums.DeviceRebindingApprovalStatus;

import java.time.OffsetDateTime;

public record DeviceRebindingApprovalResponse(
        String approvalId,
        String userId,
        String sourceBindingId,
        DeviceRebindingApprovalStatus status,
        OffsetDateTime expiresAt,
        String version) {
}
