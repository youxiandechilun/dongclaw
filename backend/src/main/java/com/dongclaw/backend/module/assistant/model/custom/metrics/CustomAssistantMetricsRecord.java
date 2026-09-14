package com.dongclaw.backend.module.assistant.model.custom.metrics;

import java.math.BigDecimal;

public record CustomAssistantMetricsRecord(
        long activeAssistantCount,
        long createdTodayCount,
        long completedWizardCount,
        long terminalWizardCount,
        String mostFrequentFailureCode,
        BigDecimal averageSkillCount,
        Long configurationVersion) {
}
