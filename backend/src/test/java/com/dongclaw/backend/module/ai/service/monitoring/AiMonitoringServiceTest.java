package com.dongclaw.backend.module.ai.service.monitoring;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.AiMonitoringMapper;
import com.dongclaw.backend.module.ai.model.monitoring.AiCostGroupBy;
import com.dongclaw.backend.module.ai.model.monitoring.AiMonitoringSummaryRecord;
import com.dongclaw.backend.module.ai.model.request.monitoring.AiCostStatisticsQuery;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiMonitoringServiceTest {

    private final AiMonitoringMapper mapper = mock(AiMonitoringMapper.class);
    private final AiMonitoringService service = new AiMonitoringService(mapper);

    @Test
    void shouldKeepErrorRateUnknownWhenThereAreNoProviderRequests() {
        when(mapper.summary(any(), any())).thenReturn(new AiMonitoringSummaryRecord(
                1, 2, 3, 4, 0, 0, 0, 0, 0, 0, null));
        when(mapper.costsByCurrency(any(), any())).thenReturn(List.of());

        final var summary = service.summary();

        assertThat(summary.errorRateBasisPoints24h()).isNull();
        assertThat(summary.actualCosts24h()).isEmpty();
        assertThat(summary.estimatedCosts24h()).isEmpty();
    }

    @Test
    void shouldRejectInvalidOrExcessiveStatisticsRange() {
        final OffsetDateTime now = OffsetDateTime.now();

        assertCode(new AiCostStatisticsQuery(
                now, now, AiCostGroupBy.DAY), BusinessCode.COMMON_VALIDATION_FAILED);
        assertCode(new AiCostStatisticsQuery(
                now.minusDays(91), now, AiCostGroupBy.DAY),
                BusinessCode.COMMON_VALIDATION_FAILED);
    }

    private void assertCode(AiCostStatisticsQuery query, String code) {
        assertThatThrownBy(() -> service.costStatistics(query))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(code));
    }
}
