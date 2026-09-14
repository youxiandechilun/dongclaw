package com.dongclaw.backend.module.assistant.model.response.custom;

public record CustomAssistantMetricResponse(
        String metric,
        String period,
        String value,
        String todayValue,
        String completionRate,
        String failureReason,
        String averageSkillCount,
        String avatarCost,
        String configurationVersion) {
}
