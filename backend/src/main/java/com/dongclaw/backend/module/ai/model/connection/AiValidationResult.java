package com.dongclaw.backend.module.ai.model.connection;

public record AiValidationResult(
        boolean valid,
        String code,
        String message) {
}
