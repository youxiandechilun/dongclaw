package com.dongclaw.backend.module.avatar.model.command;

public record AvatarReviewCreation(
        String publicId,
        long resourceId,
        long userId) {
}
