import { api } from "@/api/core/http";
import { ApiError, unwrap } from "@/api/core/errors";
import type { components } from "@/api/generated/schema";

type Schemas = components["schemas"];
export type DashboardSummary = Schemas["com.dongclaw.backend.module.dashboard.model.DashboardModels.Summary"];
export type BusinessTrend = Schemas["com.dongclaw.backend.module.dashboard.model.DashboardModels.BusinessTrend"];
export type UserTaskTrend = Schemas["com.dongclaw.backend.module.dashboard.model.DashboardModels.UserTaskTrend"];
export type AssistantRanking = Schemas["com.dongclaw.backend.module.dashboard.model.DashboardModels.AssistantRanking"];
export type CustomMetric = Schemas["com.dongclaw.backend.module.dashboard.model.DashboardModels.CustomAssistantMetric"];
export type DashboardRange = "TODAY" | "LAST_7_DAYS" | "LAST_30_DAYS" | "THIS_MONTH";

function ensureOk(status: number): void {
  if (status >= 400)
    throw new ApiError({
      status,
      code: "DASHBOARD_LOAD_FAILED",
      message: "经营数据加载失败，请检查后端服务。",
    });
}

export interface DashboardData {
  readonly summary: DashboardSummary;
  readonly businessTrends: readonly BusinessTrend[];
  readonly userTaskTrends: readonly UserTaskTrend[];
  readonly rankings: readonly AssistantRanking[];
  readonly customMetrics: readonly CustomMetric[];
}

export async function loadDashboard(range: DashboardRange): Promise<DashboardData> {
  const [summaryResult, businessResult, userTaskResult, rankingResult, customResult] = await Promise.all([
    api.GET("/api/admin/v1/dashboard/summary"),
    api.GET("/api/admin/v1/dashboard/business-trends", {
      params: { query: { range } },
    }),
    api.GET("/api/admin/v1/dashboard/user-task-trends", {
      params: { query: { range } },
    }),
    api.GET("/api/admin/v1/dashboard/official-assistant-ranking"),
    api.GET("/api/admin/v1/dashboard/custom-assistant-metrics"),
  ]);
  for (const result of [summaryResult, businessResult, userTaskResult, rankingResult, customResult]) {
    ensureOk(result.response.status);
  }
  return {
    summary: unwrap(summaryResult.data),
    businessTrends: unwrap(businessResult.data),
    userTaskTrends: unwrap(userTaskResult.data),
    rankings: unwrap(rankingResult.data),
    customMetrics: unwrap(customResult.data),
  };
}
