package com.dongclaw.backend.module.assistant.model.response.client;

public record OfficialAssistantCatalogItemResponse(
        String assistantId,
        String code,
        String name,
        String roleSummary,
        String avatarUrl,
        String avatarResourceVersion,
        int sortOrder,
        boolean enabled) {
}
