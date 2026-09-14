package com.dongclaw.backend.module.avatar.model.command;

public record AvatarSettingsUpdate(
        long maxFileSizeBytes,
        int minWidth,
        int maxWidth,
        int minHeight,
        int maxHeight,
        int maxUserUploadsPerDay,
        Long defaultResourceId,
        long updatedBy,
        long version) {
}
