package com.dongclaw.backend.module.avatar.model.command;

import com.dongclaw.backend.module.avatar.model.enums.AvatarGroupStatus;

public record AvatarGroupUpdate(
        long id,
        String label,
        int sortOrder,
        AvatarGroupStatus status,
        long administratorId,
        long version) {
}
