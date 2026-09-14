package com.dongclaw.backend.module.ai.provider.model.anthropic;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnthropicContentBlock(String type, String text) {
}
