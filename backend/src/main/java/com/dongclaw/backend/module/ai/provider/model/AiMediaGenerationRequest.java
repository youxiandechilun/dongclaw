package com.dongclaw.backend.module.ai.provider.model;

import java.util.List;

public record AiMediaGenerationRequest(
        String modelIdentifier,
        String prompt,
        List<String> referenceImageDataUrls,
        int durationSeconds,
        int requestTimeoutMs) {

    public AiMediaGenerationRequest {
        referenceImageDataUrls = List.copyOf(referenceImageDataUrls);
    }
}
