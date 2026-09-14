package com.dongclaw.backend.module.ai.provider.model.anthropic;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AnthropicMessageRequest(
        String model,
        @JsonProperty("max_tokens") int maximumTokens,
        String system,
        List<AnthropicMessage> messages) {
}
