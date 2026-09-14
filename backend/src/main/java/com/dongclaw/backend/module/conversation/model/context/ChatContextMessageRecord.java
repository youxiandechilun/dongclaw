package com.dongclaw.backend.module.conversation.model.context;

import com.dongclaw.backend.module.conversation.model.message.ChatMessageRole;

public record ChatContextMessageRecord(
        long id,
        String publicId,
        ChatMessageRole role,
        String content) {
}
