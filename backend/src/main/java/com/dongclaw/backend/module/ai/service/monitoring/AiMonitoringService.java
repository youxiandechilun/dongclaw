package com.dongclaw.backend.module.ai.service.monitoring;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.AiMonitoringMapper;
import com.dongclaw.backend.module.ai.model.monitoring.AiCostAmountRecord;
import com.dongclaw.backend.module.ai.model.monitoring.AiCostStatisticRecord;
import com.dongclaw.backend.module.ai.model.monitoring.AiMonitoringSummaryRecord;
import com.dongclaw.backend.module.ai.model.request.monitoring.AiCostStatisticsQuery;
import com.dongclaw.backend.module.ai.model.response.monitoring.AiCostAmountResponse;
import com.dongclaw.backend.module.ai.model.response.monitoring.AiCostStatisticResponse;
import com.dongclaw.backend.module.ai.model.response.monitoring.AiCostStatisticsResponse;
import com.dongclaw.backend.module.ai.model.response.monitoring.AiMonitoringSummaryResponse;
import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AiMonitoringService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Duration DEFAULT_RANGE = Duration.ofDays(7);
    private static final Duration MAXIMUM_RANGE = Duration.ofDays(90);

    private final AiMonitoringMapper monitoringMapper;

    public AiMonitoringService(AiMonitoringMapper monitoringMapper) {
        this.monitoringMapper = monitoringMapper;
    }

    public AiCostStatisticsResponse costStatistics(AiCostStatisticsQuery query) {
        final OffsetDateTime endAt = normalize(
                query.endAt() == null ? OffsetDateTime.now(BUSINESS_ZONE) : query.endAt());
        final OffsetDateTime startAt = normalize(
                query.startAt() == null ? endAt.minus(DEFAULT_RANGE) : query.startAt());
        validateRange(startAt, endAt);
        final AiCostStatisticsQuery resolved = new AiCostStatisticsQuery(
                startAt, endAt, query.groupBy());
        final List<AiCostStatisticResponse> items = monitoringMapper.costStatistics(resolved)
                .stream().map(this::response).toList();
        return new AiCostStatisticsResponse(startAt, endAt, query.groupBy(), items);
    }

    public AiMonitoringSummaryResponse summary() {
        final OffsetDateTime endAt = OffsetDateTime.now(BUSINESS_ZONE);
        final OffsetDateTime startAt = endAt.minusHours(24);
        final AiMonitoringSummaryRecord summary = monitoringMapper.summary(startAt, endAt);
        final List<AiCostAmountRecord> costs = monitoringMapper.costsByCurrency(startAt, endAt);
        final Integer errorRate = summary.requestCount24h() == 0 ? null
                : BigDecimal.valueOf(summary.failedRequestCount24h())
                        .multiply(BigDecimal.valueOf(10_000))
                        .divide(BigDecimal.valueOf(summary.requestCount24h()),
                                0, RoundingMode.HALF_UP)
                        .intValueExact();
        return new AiMonitoringSummaryResponse(
                string(summary.activeConnectionCount()), string(summary.activeModelCount()),
                string(summary.activeRouteCount()), string(summary.activeBillingRuleCount()),
                string(summary.runningTaskCount()), string(summary.failedTaskCount24h()),
                string(summary.requestCount24h()), string(summary.failedRequestCount24h()),
                errorRate, amounts(costs, AiCostBasis.ACTUAL),
                amounts(costs, AiCostBasis.ESTIMATED),
                string(summary.unknownCostRecordCount24h()),
                string(summary.unhealthyConnectionCount()), summary.latestSnapshotAt());
    }

    private void validateRange(OffsetDateTime startAt, OffsetDateTime endAt) {
        final Duration range = Duration.between(startAt.toInstant(), endAt.toInstant());
        if (range.isNegative() || range.isZero()) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "成本统计开始时间必须早于结束时间");
        }
        if (range.compareTo(MAXIMUM_RANGE) > 0) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "成本统计时间跨度不能超过 90 天");
        }
    }

    private OffsetDateTime normalize(OffsetDateTime value) {
        return value.atZoneSameInstant(BUSINESS_ZONE).toOffsetDateTime();
    }

    private AiCostStatisticResponse response(AiCostStatisticRecord record) {
        return new AiCostStatisticResponse(
                record.dimensionKey(), record.dimensionName(), record.costBasis(),
                record.currency(), string(record.requestCount()), string(record.succeededCount()),
                string(record.inputUnits()), string(record.outputUnits()),
                string(record.imageCount()), string(record.videoSeconds()),
                string(record.costMinor()));
    }

    private List<AiCostAmountResponse> amounts(
            List<AiCostAmountRecord> records,
            AiCostBasis basis) {
        return records.stream().filter(record -> record.costBasis() == basis)
                .map(record -> new AiCostAmountResponse(
                        record.currency(), string(record.costMinor())))
                .toList();
    }

    private String string(long value) {
        return Long.toString(value);
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }
}
