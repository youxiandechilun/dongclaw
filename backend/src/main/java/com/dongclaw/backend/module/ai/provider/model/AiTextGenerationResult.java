package com.dongclaw.backend.module.ai.provider.model;

public record AiTextGenerationResult(
        String providerRequestId,
        String text,
        AiProviderUsage usage,
        long latencyMs) {
}
