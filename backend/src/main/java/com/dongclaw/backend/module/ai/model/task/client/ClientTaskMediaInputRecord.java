package com.dongclaw.backend.module.ai.model.task.client;

public record ClientTaskMediaInputRecord(
        long id,
        long taskId,
        String materialId,
        String fileName,
        String mimeType,
        byte[] content,
        String contentSha256,
        long sizeBytes) {

    public String dataUrl() {
        if (!mimeType.startsWith("image/") || content.length == 0) {
            throw new IllegalStateException("只有图片媒体输入可以转换为 data URL");
        }
        return "data:" + mimeType + ";base64,"
                + java.util.Base64.getEncoder().encodeToString(content);
    }
}
