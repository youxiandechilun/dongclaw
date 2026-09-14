package com.dongclaw.backend.module.ai.provider.model.openai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiModelCatalogResponse(List<OpenAiModelItem> data) {
}
