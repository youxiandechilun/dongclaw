package com.dongclaw.backend.module.assistant.model.response.client;

import java.time.OffsetDateTime;
import java.util.List;

public record OfficialAssistantCatalogResponse(
        String catalogVersion,
        List<OfficialAssistantCatalogItemResponse> assistants,
        OffsetDateTime updatedAt) {
}
