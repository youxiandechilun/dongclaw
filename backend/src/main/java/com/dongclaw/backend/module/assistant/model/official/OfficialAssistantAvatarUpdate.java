package com.dongclaw.backend.module.assistant.model.official;

public record OfficialAssistantAvatarUpdate(
        long id,
        String avatarUrl,
        long avatarResourceVersion,
        long version) {
}
