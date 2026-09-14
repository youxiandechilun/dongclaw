package com.dongclaw.backend.module.ai.model.response.monitoring;

import com.dongclaw.backend.module.ai.model.monitoring.AiCostGroupBy;

import java.time.OffsetDateTime;
import java.util.List;

public record AiCostStatisticsResponse(
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        AiCostGroupBy groupBy,
        List<AiCostStatisticResponse> items) {
}
