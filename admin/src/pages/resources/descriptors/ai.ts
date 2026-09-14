import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { DisplayPage, ResourceDefinition } from "../display";
import { mapItems, toneOf } from "../display";
import { dataOf, pageOf } from "./helpers";

type S = components["schemas"];
type Task = S["com.dongclaw.backend.module.ai.model.response.task.AiTaskResponse"];
type Cost = S["com.dongclaw.backend.module.ai.model.response.monitoring.AiCostStatisticResponse"];
type Usage = S["com.dongclaw.backend.module.ai.model.response.usage.AiUsageRecordResponse"];
type Monitor = S["com.dongclaw.backend.module.ai.model.response.monitoring.AiMonitoringSummaryResponse"];
type CostAmount = S["com.dongclaw.backend.module.ai.model.response.monitoring.AiCostAmountResponse"];

function taskStatus(value?: string): Task["status"] {
  return ["CREATED", "POINTS_RESERVED", "RUNNING", "WAITING_DOWNLOAD", "SUCCEEDED", "FAILED", "CANCELLED", "SETTLED"].includes(value ?? "") ? (value as Task["status"]) : undefined;
}
function formatCosts(costs?: readonly CostAmount[]): string {
  if (!costs?.length) return "暂不可用";
  return costs.map((cost) => `${fallback(cost.currency)} ${fallback(cost.costMinor)}`).join(" / ");
}
function monitorPage(item: Monitor): DisplayPage {
  return mapItems([item], (value) => ({
    id: "monitoring-summary",
    cells: [
      "近 24 小时汇总",
      formatInteger(value.activeConnectionCount),
      formatInteger(value.activeModelCount),
      formatInteger(value.runningTaskCount),
      formatInteger(value.failedTaskCount24h),
      formatInteger(value.requestCount24h),
      `${fallback(value.errorRateBasisPoints24h)} bp`,
      formatCosts(value.actualCosts24h),
      formatCosts(value.estimatedCosts24h),
      formatInteger(value.unknownCostRecordCount24h),
      formatInteger(value.unhealthyConnectionCount),
      formatDateTime(value.latestSnapshotAt),
    ],
    status: Number(value.unhealthyConnectionCount ?? 0) > 0 ? "DEGRADED" : "UP",
    statusTone: Number(value.unhealthyConnectionCount ?? 0) > 0 ? "warning" : "success",
  }));
}

export const aiDefinitions: readonly ResourceDefinition[] = [
  {
    key: "tasks",
    title: "任务记录",
    description: "查看任务全生命周期、模型与配置版本、积分预留结算、结果下载和错误元数据。",
    views: [
      {
        key: "tasks",
        label: "AI 任务",
        columns: ["任务编号", "用户编号", "助手", "任务类型", "模型", "尝试次数", "预留积分", "结算积分", "退还积分", "上游任务号", "创建时间", "完成时间"],
        keywordPlaceholder: "任务、用户或上游任务编号",
        statusOptions: [
          { label: "执行中", value: "RUNNING" },
          { label: "已完成", value: "SUCCEEDED" },
          { label: "失败", value: "FAILED" },
          { label: "待结算", value: "POINTS_RESERVED" },
        ],
        async load(p) {
          const r = await api.GET("/api/admin/v1/ai-tasks", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                status: taskStatus(p.status),
                keyword: p.keyword,
              },
            },
          });
          return pageOf<Task>(r, "任务记录加载失败。", (i) => ({
            id: fallback(i.taskId),
            cells: [
              fallback(i.taskId),
              fallback(i.userId),
              fallback(i.assistantCode ?? i.assistantId),
              fallback(i.taskType),
              fallback(i.modelName ?? i.modelId),
              formatInteger(i.attemptNumber),
              formatInteger(i.reservedPoints),
              formatInteger(i.settledPoints),
              formatInteger(i.refundedPoints),
              fallback(i.providerTaskId),
              formatDateTime(i.createdAt),
              formatDateTime(i.completedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/ai/tasks/${i.taskId}`,
          }));
        },
      },
    ],
  },
  {
    key: "usage",
    title: "用量与成本",
    description: "按时间、模型、连接和成本依据查看真实用量及上游成本；未知成本保持未知。",
    views: [
      {
        key: "statistics",
        label: "成本统计",
        columns: ["维度", "名称", "币种", "请求数", "成功数", "输入用量", "输出用量", "图片数", "视频秒数", "成本"],
        async load() {
          const r = await api.GET("/api/admin/v1/usage-cost-statistics", {
            params: { query: { groupBy: "MODEL" } },
          });
          const d = dataOf(r, "成本统计加载失败。");
          return mapItems<Cost>(d.items ?? [], (i) => ({
            id: fallback(i.dimensionKey),
            cells: [
              fallback(i.dimensionKey),
              fallback(i.dimensionName),
              fallback(i.currency),
              formatInteger(i.requestCount),
              formatInteger(i.succeededCount),
              formatInteger(i.inputUnits),
              formatInteger(i.outputUnits),
              formatInteger(i.imageCount),
              formatInteger(i.videoSeconds),
              formatFen(i.costMinor),
            ],
            status: fallback(i.costBasis),
            statusTone: toneOf(i.costBasis),
          }));
        },
      },
      {
        key: "records",
        label: "用量明细",
        columns: ["记录编号", "任务编号", "模型", "连接版本", "输入用量", "输出用量", "图片", "视频秒数", "成本", "币种", "耗时", "发生时间"],
        keywordPlaceholder: "输入任务编号",
        async load(p) {
          const r = await api.GET("/api/admin/v1/ai-service-usage-records", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                taskId: p.keyword,
              },
            },
          });
          return pageOf<Usage>(r, "用量明细加载失败。", (i) => ({
            id: fallback(i.usageRecordId),
            cells: [
              fallback(i.usageRecordId),
              fallback(i.taskId),
              fallback(i.modelName ?? i.modelId),
              fallback(i.connectionConfigurationId),
              formatInteger(i.inputUnits),
              formatInteger(i.outputUnits),
              formatInteger(i.imageCount),
              formatInteger(i.videoSeconds),
              formatFen(i.costMinor),
              fallback(i.currency),
              `${fallback(i.latencyMs)} ms`,
              formatDateTime(i.occurredAt),
            ],
            status: i.succeeded ? "SUCCESS" : "FAILED",
            statusTone: i.succeeded ? "success" : "danger",
          }));
        },
      },
    ],
  },
  {
    key: "monitoring",
    title: "AI 服务监控",
    description: "查看连接、模型、路由、规则、运行任务与最近 24 小时成本健康概况。",
    views: [
      {
        key: "summary",
        label: "监控摘要",
        columns: ["范围", "活动连接", "活动模型", "运行任务", "失败任务", "请求数", "错误率", "实际成本", "估算成本", "未知成本记录", "异常连接", "快照时间"],
        async load() {
          const r = await api.GET("/api/admin/v1/ai-service-monitoring/summary");
          return monitorPage(dataOf(r, "AI 服务监控加载失败。"));
        },
      },
    ],
  },
];
