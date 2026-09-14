package com.dongclaw.backend.module.avatar.model.command;

import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;

public record AvatarResourceUpdate(
        long id,
        Long groupId,
        String label,
        int sortOrder,
        AvatarResourceStatus status,
        long version) {
}
