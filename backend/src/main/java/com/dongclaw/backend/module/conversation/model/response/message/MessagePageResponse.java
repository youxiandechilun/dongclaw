package com.dongclaw.backend.module.conversation.model.response.message;

import java.util.List;

public record MessagePageResponse(
        List<ChatMessageResponse> items,
        boolean hasMore,
        String nextCursor) {

    public MessagePageResponse {
        items = List.copyOf(items);
    }
}
