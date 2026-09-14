package com.dongclaw.backend.module.assistant.model.official;

public record OfficialAssistantMarkdown(
        String code,
        String name,
        String roleSummary,
        String roleInstruction,
        String greeting) {
}
