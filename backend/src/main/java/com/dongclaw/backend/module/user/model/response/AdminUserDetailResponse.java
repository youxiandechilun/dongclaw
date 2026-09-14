package com.dongclaw.backend.module.user.model.response;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

import java.time.OffsetDateTime;
import java.util.List;

public record AdminUserDetailResponse(
        String userId,
        String emailMasked,
        String phoneMasked,
        UserStatus status,
        String statusLabel,
        String statusReason,
        String availablePoints,
        String pointAccountVersion,
        String totalRechargeFen,
        String totalConsumedPoints,
        String taskCount,
        OffsetDateTime createdAt,
        OffsetDateTime lastActiveAt,
        String version,
        List<String> allowedActions) {
}
