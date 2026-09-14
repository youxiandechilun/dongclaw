package com.dongclaw.backend.module.ai.provider.model;

public record AiTextGenerationRequest(
        String modelIdentifier,
        String systemInstruction,
        String userContent,
        int maximumOutputUnits,
        int requestTimeoutMs) {
}
