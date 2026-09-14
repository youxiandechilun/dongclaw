package com.dongclaw.backend.module.ai.provider.model;

public record AiMediaGenerationResult(
        String providerRequestId,
        String mediaUrl,
        String mediaType,
        Integer durationSeconds,
        Long latencyMs) {
}
