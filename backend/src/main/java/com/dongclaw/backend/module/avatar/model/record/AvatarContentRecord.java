package com.dongclaw.backend.module.avatar.model.record;

public record AvatarContentRecord(
        String publicId,
        String mediaType,
        String contentSha256,
        long resourceVersion,
        byte[] content) {

    public AvatarContentRecord {
        content = content.clone();
    }

    @Override
    public byte[] content() {
        return content.clone();
    }
}


