package com.dongclaw.backend.module.dashboard.service;

import com.dongclaw.backend.module.dashboard.model.enums.DashboardRange;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class DashboardIntegrationTest {

    @Autowired private DashboardService dashboardService;

    @Test
    void shouldExecuteAllDashboardAggregationsWithoutSyntheticRows() {
        final var summary = dashboardService.summary();
        assertThat(summary.totalUsers()).isNotNull();
        assertThat(summary.todayTaskCount()).isNotNull();
        assertThat(summary.todayTaskSuccessRate()).isNotNull();

        assertThat(dashboardService.businessTrends(DashboardRange.LAST_7_DAYS))
                .hasSize(7)
                .allSatisfy(item -> {
                    assertThat(item.time()).isNotBlank();
                    assertThat(item.rechargeAmount()).isNotNull();
                    assertThat(item.upstreamCost()).isNotNull();
                    assertThat(item.consumedPointValue()).isNull();
                    assertThat(item.operatingDifference()).isNull();
                });
        assertThat(dashboardService.userTaskTrends(DashboardRange.LAST_7_DAYS))
                .hasSize(7)
                .allSatisfy(item -> assertThat(item.totalTasks()).isNotNull());
        assertThat(dashboardService.officialAssistantRanking()).hasSizeLessThanOrEqualTo(10);
        assertThat(dashboardService.customAssistantMetrics())
                .extracting(item -> item.metric())
                .containsExactly(
                        "CUSTOM_ASSISTANT_TOTAL", "CUSTOM_ASSISTANT_CREATED",
                        "CUSTOM_ASSISTANT_ACTIVE", "WIZARD_COMPLETION_RATE",
                        "SKILL_INSTALLATION_TOTAL", "SKILL_INSTALLATION_CREATED");
    }
}
