package com.dongclaw.backend.module.avatar.model.record;

import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceSource;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;

import java.time.OffsetDateTime;

public record AvatarResourceRecord(
        long id,
        String publicId,
        Long ownerUserId,
        String ownerPublicId,
        Long groupId,
        String groupPublicId,
        String groupLabel,
        AvatarResourceSource source,
        String label,
        String mediaType,
        long byteSize,
        int width,
        int height,
        String contentSha256,
        AvatarResourceStatus status,
        int sortOrder,
        long resourceVersion,
        String reviewReason,
        OffsetDateTime reviewedAt,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}


