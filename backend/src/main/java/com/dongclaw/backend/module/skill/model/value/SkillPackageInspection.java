package com.dongclaw.backend.module.skill.model.value;

public record SkillPackageInspection(
        byte[] content,
        String mediaType,
        long byteSize,
        String sha256,
        String signingKeyFingerprint) {
}
