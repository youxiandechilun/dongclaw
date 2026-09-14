package com.dongclaw.backend.module.avatar.model.value;

public record AvatarImageInspection(
        String mediaType,
        long byteSize,
        int width,
        int height,
        String sha256,
        byte[] content) {

    public AvatarImageInspection {
        content = content.clone();
    }

    @Override
    public byte[] content() {
        return content.clone();
    }
}


