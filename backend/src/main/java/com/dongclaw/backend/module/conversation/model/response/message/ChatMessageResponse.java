package com.dongclaw.backend.module.conversation.model.response.message;

import com.dongclaw.backend.module.conversation.model.message.ChatMessageOrigin;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRole;

import java.time.OffsetDateTime;
import java.util.List;

public record ChatMessageResponse(
        String messageId,
        String sessionId,
        ChatMessageRole role,
        ChatMessageOrigin origin,
        String originChannelLabel,
        String content,
        String contentSha256,
        OffsetDateTime contentExpiresAt,
        boolean contentAvailable,
        List<MessageAttachmentResponse> attachments,
        String taskId,
        RecognitionResultResponse recognition,
        OffsetDateTime createdAt) {

    public ChatMessageResponse {
        attachments = List.copyOf(attachments);
    }
}
