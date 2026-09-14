package com.dongclaw.backend.module.skill.model.value;

import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;

public record SkillMarkdownMetadata(
        String skillKey,
        String name,
        String summary,
        String description,
        String semanticVersion,
        String publisher,
        SkillPermissionLevel permissionLevel) {
}
