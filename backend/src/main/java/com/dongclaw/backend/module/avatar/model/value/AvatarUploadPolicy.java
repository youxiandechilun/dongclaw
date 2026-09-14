package com.dongclaw.backend.module.avatar.model.value;

import java.util.List;

public record AvatarUploadPolicy(
        long maxFileSizeBytes,
        int minWidth,
        int maxWidth,
        int minHeight,
        int maxHeight,
        int maxUserUploadsPerDay,
        List<String> allowedMediaTypes) {

    public AvatarUploadPolicy {
        allowedMediaTypes = List.copyOf(allowedMediaTypes);
    }
}


