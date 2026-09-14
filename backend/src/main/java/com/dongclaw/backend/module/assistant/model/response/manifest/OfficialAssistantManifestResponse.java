package com.dongclaw.backend.module.assistant.model.response.manifest;

import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestOperation;
import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestStatus;

import java.time.OffsetDateTime;

public record OfficialAssistantManifestResponse(
        String manifestId,
        String manifestVersion,
        OfficialAssistantManifestStatus status,
        OfficialAssistantManifestOperation operation,
        String rollbackSourceManifestId,
        String assistantCount,
        OffsetDateTime publishedAt) {
}
