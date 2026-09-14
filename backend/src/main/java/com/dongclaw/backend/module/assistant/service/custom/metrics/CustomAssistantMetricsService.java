package com.dongclaw.backend.module.assistant.service.custom.metrics;

import com.dongclaw.backend.module.assistant.mapper.CustomAssistantMetricsMapper;
import com.dongclaw.backend.module.assistant.model.custom.metrics.CustomAssistantMetricsRecord;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantMetricResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class CustomAssistantMetricsService {

    private final CustomAssistantMetricsMapper metricsMapper;

    public CustomAssistantMetricsService(CustomAssistantMetricsMapper metricsMapper) {
        this.metricsMapper = metricsMapper;
    }

    @Transactional(readOnly = true)
    public List<CustomAssistantMetricResponse> metrics() {
        final CustomAssistantMetricsRecord metrics = metricsMapper.aggregate();
        final String completionRate = metrics.terminalWizardCount() == 0
                ? null : percentage(
                metrics.completedWizardCount(), metrics.terminalWizardCount());
        final String averageSkillCount = metrics.averageSkillCount() == null
                ? null : metrics.averageSkillCount().setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
        return List.of(new CustomAssistantMetricResponse(
                "CUSTOM_ASSISTANT_OPERATION", "ALL_TIME",
                Long.toString(metrics.activeAssistantCount()),
                Long.toString(metrics.createdTodayCount()), completionRate,
                metrics.mostFrequentFailureCode(), averageSkillCount,
                null, metrics.configurationVersion() == null
                ? null : Long.toString(metrics.configurationVersion())));
    }

    private String percentage(long numerator, long denominator) {
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
                .toPlainString() + "%";
    }
}
