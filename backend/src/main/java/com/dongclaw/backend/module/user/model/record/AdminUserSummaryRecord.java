package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

import java.time.OffsetDateTime;

public record AdminUserSummaryRecord(
        long id,
        String publicId,
        String email,
        String phone,
        UserStatus status,
        OffsetDateTime lastActiveAt,
        String statusReason,
        OffsetDateTime createdAt,
        long version,
        long availablePoints,
        long pointAccountVersion,
        long totalRechargeFen,
        long totalConsumedPoints,
        long taskCount) {
}
