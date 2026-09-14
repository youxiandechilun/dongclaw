package com.dongclaw.backend.module.avatar.model.record;

import java.time.OffsetDateTime;

public record AvatarUploadSettingsRecord(
        int singletonKey,
        long maxFileSizeBytes,
        int minWidth,
        int maxWidth,
        int minHeight,
        int maxHeight,
        int maxUserUploadsPerDay,
        Long defaultResourceId,
        String defaultResourcePublicId,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}


