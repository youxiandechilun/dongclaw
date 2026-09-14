package com.dongclaw.backend.module.conversation.model.response.session;

import java.util.List;

public record SessionOpeningResponse(
        String assistantId,
        String greeting,
        List<SuggestedPromptResponse> suggestedPrompts) {

    public SessionOpeningResponse {
        suggestedPrompts = List.copyOf(suggestedPrompts);
    }
}
