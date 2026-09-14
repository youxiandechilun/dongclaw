package com.dongclaw.backend.module.conversation.model.response.message;

public record MessageAttachmentResponse(
        String attachmentId,
        String fileName,
        String fileType,
        String sizeBytes,
        String thumbnailUrl) {
}
