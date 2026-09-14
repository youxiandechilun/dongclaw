package com.dongclaw.backend.module.dashboard.service;

import com.dongclaw.backend.module.dashboard.mapper.DashboardMapper;
import com.dongclaw.backend.module.dashboard.model.DashboardModels;
import com.dongclaw.backend.module.dashboard.model.enums.DashboardRange;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;

@Service
public class DashboardService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final DashboardMapper dashboardMapper;

    public DashboardService(DashboardMapper dashboardMapper) {
        this.dashboardMapper = dashboardMapper;
    }

    public DashboardModels.Summary summary() {
        final DashboardModels.SummaryAggregate aggregate = dashboardMapper.summary();
        final DashboardModels.TaskCounts taskCounts = dashboardMapper.todayTaskCounts();
        return new DashboardModels.Summary(
                Long.toString(aggregate.totalUsers()),
                Long.toString(aggregate.todayNewUsers()),
                Long.toString(aggregate.todayRechargeAmount()),
                Long.toString(aggregate.monthRechargeAmount()),
                Long.toString(aggregate.todayPointConsumption()),
                comparison(aggregate.todayPointConsumption(),
                        aggregate.yesterdayPointConsumption()),
                Long.toString(aggregate.todayUpstreamCost()),
                Long.toString(taskCounts.totalTasks()),
                rate(taskCounts.successTasks(), taskCounts.totalTasks()),
                aggregate.lowestServiceBalance() == null
                        ? null : Long.toString(aggregate.lowestServiceBalance()),
                aggregate.lowestServiceName());
    }

    public List<DashboardModels.BusinessTrend> businessTrends(DashboardRange range) {
        final LocalDate start = startDate(range);
        final List<DashboardModels.BusinessAggregate> aggregates =
                dashboardMapper.businessTrends(start);
        return days(start).stream().map(day -> {
            final DashboardModels.BusinessAggregate value = aggregates.stream()
                    .filter(item -> item.time().equals(day))
                    .findFirst()
                    .orElse(null);
            return new DashboardModels.BusinessTrend(
                    day.toString(), value == null ? "0" : Long.toString(value.rechargeAmount()),
                    null, value == null ? "0" : Long.toString(value.upstreamCost()), null);
        }).toList();
    }

    public List<DashboardModels.UserTaskTrend> userTaskTrends(DashboardRange range) {
        final LocalDate start = startDate(range);
        final List<DashboardModels.UserTaskAggregate> aggregates =
                dashboardMapper.userTaskTrends(start);
        return days(start).stream()
                .map(day -> userTaskTrend(day, aggregates.stream()
                        .filter(item -> item.time().equals(day))
                        .findFirst()
                        .orElse(null)))
                .toList();
    }

    public List<DashboardModels.AssistantRanking> officialAssistantRanking() {
        final List<DashboardModels.AssistantRankingAggregate> aggregates =
                dashboardMapper.officialAssistantRanking();
        return IntStream.range(0, aggregates.size()).mapToObj(index -> {
            final DashboardModels.AssistantRankingAggregate item = aggregates.get(index);
            return new DashboardModels.AssistantRanking(
                    Integer.toString(index + 1), item.assistantId(), item.name(),
                    Long.toString(item.users()), Long.toString(item.tasks()),
                    Long.toString(item.pointConsumption()), Long.toString(item.upstreamCost()),
                    item.tasks() == 0 ? "0" : Long.toString(item.upstreamCost() / item.tasks()),
                    rate(item.successTasks(), item.tasks()));
        }).toList();
    }

    public List<DashboardModels.CustomAssistantMetric> customAssistantMetrics() {
        final DashboardModels.CustomMetricAggregate value = dashboardMapper.customMetrics();
        return List.of(
                metric("CUSTOM_ASSISTANT_TOTAL", value.totalAssistants(), "ALL"),
                metric("CUSTOM_ASSISTANT_CREATED", value.todayAssistants(), "TODAY"),
                metric("CUSTOM_ASSISTANT_ACTIVE", value.activeAssistants(), "CURRENT"),
                new DashboardModels.CustomAssistantMetric(
                        "WIZARD_COMPLETION_RATE",
                        rate(value.completedWizardSessions(), value.wizardSessions()), "ALL"),
                metric("SKILL_INSTALLATION_TOTAL", value.totalSkillInstallations(), "ALL"),
                metric("SKILL_INSTALLATION_CREATED", value.todaySkillInstallations(), "TODAY"));
    }

    private DashboardModels.UserTaskTrend userTaskTrend(
            LocalDate day, DashboardModels.UserTaskAggregate value) {
        if (value == null) {
            return new DashboardModels.UserTaskTrend(
                    day.toString(), "0", "0", "0", "0", "0", "0", "0", null, "0");
        }
        return new DashboardModels.UserTaskTrend(
                day.toString(), Long.toString(value.newUsers()),
                Long.toString(value.activeUsers()), Long.toString(value.rechargeUsers()),
                Long.toString(value.firstRechargeUsers()), Long.toString(value.totalTasks()),
                Long.toString(value.successTasks()), Long.toString(value.failedTasks()),
                value.averageDurationMillis() == null
                        ? null : Long.toString(value.averageDurationMillis()),
                rate(value.successTasks(), value.totalTasks()));
    }

    private DashboardModels.CustomAssistantMetric metric(
            String key, long value, String period) {
        return new DashboardModels.CustomAssistantMetric(key, Long.toString(value), period);
    }

    private String rate(long numerator, long denominator) {
        return denominator == 0 ? "0" : Long.toString(numerator * 10_000 / denominator);
    }

    private String comparison(long current, long previous) {
        return previous == 0 ? null : Long.toString((current - previous) * 10_000 / previous);
    }

    private LocalDate startDate(DashboardRange range) {
        return range.startDate(LocalDate.now(BUSINESS_ZONE));
    }

    /** 补齐区间内没有数据的日期，保证前端拿到连续的时间轴。 */
    private List<LocalDate> days(LocalDate start) {
        final LocalDate today = LocalDate.now(BUSINESS_ZONE);
        final int length = (int) ChronoUnit.DAYS.between(start, today) + 1;
        return IntStream.range(0, Math.max(1, length)).mapToObj(start::plusDays).toList();
    }
}
