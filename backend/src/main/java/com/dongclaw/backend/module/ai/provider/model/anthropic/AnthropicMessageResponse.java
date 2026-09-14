package com.dongclaw.backend.module.ai.provider.model.anthropic;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnthropicMessageResponse(
        String id,
        String type,
        List<AnthropicContentBlock> content,
        AnthropicUsage usage) {
}
