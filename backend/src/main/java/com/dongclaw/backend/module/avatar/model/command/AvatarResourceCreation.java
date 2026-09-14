package com.dongclaw.backend.module.avatar.model.command;

import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceSource;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;

public record AvatarResourceCreation(
        String publicId,
        Long ownerUserId,
        Long groupId,
        AvatarResourceSource source,
        String label,
        String mediaType,
        long byteSize,
        int width,
        int height,
        String contentSha256,
        byte[] content,
        AvatarResourceStatus status,
        int sortOrder,
        Long uploadedByAdmin) {

    public AvatarResourceCreation {
        content = content.clone();
    }

    @Override
    public byte[] content() {
        return content.clone();
    }
}


