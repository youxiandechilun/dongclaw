package com.dongclaw.backend.module.avatar.model.record;

import com.dongclaw.backend.module.avatar.model.enums.AvatarReviewStatus;

import java.time.OffsetDateTime;

public record AvatarReviewRecord(
        long id,
        String publicId,
        long resourceId,
        String resourcePublicId,
        long userId,
        String userPublicId,
        String userAccount,
        AvatarReviewStatus status,
        String decisionReason,
        String mediaType,
        long byteSize,
        int width,
        int height,
        OffsetDateTime reviewedAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}


