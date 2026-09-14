package com.dongclaw.backend.module.dashboard.model;

import java.time.LocalDate;
import java.util.List;

public final class DashboardModels {

    private DashboardModels() {
    }

    public record SummaryAggregate(
            long totalUsers, long todayNewUsers, long todayRechargeAmount,
            long monthRechargeAmount, long todayPointConsumption,
            long yesterdayPointConsumption, long todayUpstreamCost,
            Long lowestServiceBalance, String lowestServiceName) {
    }

    public record Summary(
            String totalUsers, String todayNewUsers, String todayRechargeAmount,
            String monthRechargeAmount, String todayPointConsumption,
            String yesterdayPointComparison, String todayUpstreamCost,
            String todayTaskCount, String todayTaskSuccessRate,
            String lowestServiceBalance, String lowestServiceName) {
    }

    public record BusinessAggregate(
            LocalDate time, long rechargeAmount, long pointConsumption,
            long upstreamCost) {
    }

    public record BusinessTrend(
            String time, String rechargeAmount, String consumedPointValue,
            String upstreamCost, String operatingDifference) {
    }

    public record UserTaskAggregate(
            LocalDate time, long newUsers, long activeUsers, long rechargeUsers,
            long firstRechargeUsers, long totalTasks, long successTasks,
            long failedTasks, Long averageDurationMillis) {
    }

    public record UserTaskTrend(
            String time, String newUsers, String activeUsers, String rechargeUsers,
            String firstRechargeUsers, String totalTasks, String successTasks,
            String failedTasks, String averageDuration, String successRate) {
    }

    public record TaskCounts(long totalTasks, long successTasks) {
    }

    public record AssistantRankingAggregate(
            String assistantId, String name, long users, long tasks,
            long pointConsumption, long upstreamCost, long successTasks) {
    }

    public record AssistantRanking(
            String rank, String assistantId, String name, String users,
            String tasks, String pointConsumption, String upstreamCost,
            String averageCost, String successRate) {
    }

    public record CustomMetricAggregate(
            long totalAssistants, long todayAssistants, long activeAssistants,
            long wizardSessions, long completedWizardSessions,
            long totalSkillInstallations, long todaySkillInstallations) {
    }

    public record CustomAssistantMetric(String metric, String value, String period) {
    }

    public record CustomAssistantMetrics(List<CustomAssistantMetric> items) {
        public CustomAssistantMetrics {
            items = List.copyOf(items);
        }
    }
}
