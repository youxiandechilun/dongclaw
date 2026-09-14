package com.dongclaw.backend.module.user.model.record;

import java.time.OffsetDateTime;

public record UserCustomAssistantSummaryRecord(
        String userPublicId, long totalAssistants, long activeAssistants,
        long deletedAssistants, long totalInstalledSkills,
        long activeInstalledSkills, long totalTasks, long successfulTasks,
        OffsetDateTime lastAssistantCreatedAt) {
}
