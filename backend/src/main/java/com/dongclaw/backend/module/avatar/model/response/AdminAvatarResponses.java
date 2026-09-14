package com.dongclaw.backend.module.avatar.model.response;

import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceSource;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;
import com.dongclaw.backend.module.avatar.model.enums.AvatarReviewStatus;

import java.time.OffsetDateTime;
import java.util.List;

public final class AdminAvatarResponses {

    private AdminAvatarResponses() {
    }

    public record Settings(
            List<String> allowedMediaTypes,
            String maxFileSizeBytes,
            int minWidth,
            int maxWidth,
            int minHeight,
            int maxHeight,
            int maxUserUploadsPerDay,
            String defaultResourceId,
            String version,
            OffsetDateTime updatedAt) {

        public Settings {
            allowedMediaTypes = List.copyOf(allowedMediaTypes);
        }
    }

    public record Group(
            String groupId,
            String label,
            int sortOrder,
            boolean enabled,
            String version,
            OffsetDateTime updatedAt) {
    }

    public record Resource(
            String avatarId,
            String groupId,
            String groupLabel,
            AvatarResourceSource source,
            String label,
            String url,
            String mediaType,
            String byteSize,
            int width,
            int height,
            AvatarResourceStatus status,
            int sortOrder,
            String resourceVersion,
            String version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record Review(
            String reviewId,
            String avatarId,
            String userId,
            String userAccount,
            AvatarReviewStatus status,
            String contentUrl,
            String mediaType,
            String byteSize,
            int width,
            int height,
            String decisionReason,
            OffsetDateTime reviewedAt,
            String version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }
}
