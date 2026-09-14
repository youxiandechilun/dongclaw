package com.dongclaw.backend.module.ai.provider.model.openai;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record OpenAiChatRequest(
        String model,
        List<OpenAiMessage> messages,
        @JsonProperty("max_tokens") int maximumTokens,
        int temperature) {
}
