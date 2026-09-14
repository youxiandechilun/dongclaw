package com.dongclaw.backend.module.ai.provider.model.openai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiChoice(int index, OpenAiMessage message) {
}
