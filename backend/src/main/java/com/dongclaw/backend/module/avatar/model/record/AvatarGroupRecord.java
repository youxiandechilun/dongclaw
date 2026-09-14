package com.dongclaw.backend.module.avatar.model.record;

import com.dongclaw.backend.module.avatar.model.enums.AvatarGroupStatus;

import java.time.OffsetDateTime;

public record AvatarGroupRecord(
        long id,
        String publicId,
        String label,
        int sortOrder,
        AvatarGroupStatus status,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}


