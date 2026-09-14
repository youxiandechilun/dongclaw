package com.dongclaw.backend.module.assistant.model.official;

public record OfficialAssistantOrderUpdate(
        long id,
        int sortOrder,
        long version) {
}
