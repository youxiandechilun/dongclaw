package com.dongclaw.backend.module.conversation.model.response.message;

public record RecognitionFieldResponse(
        String label,
        String value,
        boolean confident) {
}
