package com.dongclaw.backend.module.ai.model.task.client;

public record ClientTaskMediaInputCreation(
        long taskId,
        String materialId,
        String fileName,
        String mimeType,
        byte[] content,
        String contentSha256,
        long sizeBytes) {
}
