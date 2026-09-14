package com.dongclaw.backend.module.user.model.response;

import java.time.OffsetDateTime;

public record UserCustomAssistantSummaryResponse(
        String userId, String totalAssistants, String activeAssistants,
        String deletedAssistants, String totalInstalledSkills,
        String activeInstalledSkills, String totalTasks, String successfulTasks,
        String taskSuccessRate, OffsetDateTime lastAssistantCreatedAt) {
}
