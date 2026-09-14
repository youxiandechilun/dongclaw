package com.dongclaw.backend.module.ai.model.request.monitoring;

import com.dongclaw.backend.module.ai.model.monitoring.AiCostGroupBy;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.OffsetDateTime;

public record AiCostStatisticsQuery(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startAt,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endAt,
        @NotNull AiCostGroupBy groupBy) {
}
