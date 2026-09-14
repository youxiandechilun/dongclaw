package com.dongclaw.backend.module.assistant.model.request.official;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OfficialAssistantCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,31}") String code,
        @NotBlank @Size(max = 64) String name,
        @NotBlank @Size(max = 255) String roleSummary,
        @NotBlank @Size(max = 20_000) String roleInstruction,
        @NotBlank @Size(max = 500) String greeting,
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String sceneCode,
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String billingRuleKey,
        @NotBlank @Size(max = 1024) String avatarUrl,
        @Min(1) long avatarResourceVersion,
        @Min(0) @Max(10_000) int sortOrder) {

    public OfficialAssistantCreateRequest {
        code = strip(code);
        name = strip(name);
        roleSummary = strip(roleSummary);
        roleInstruction = strip(roleInstruction);
        greeting = strip(greeting);
        sceneCode = strip(sceneCode);
        billingRuleKey = strip(billingRuleKey);
        avatarUrl = strip(avatarUrl);
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }
}
