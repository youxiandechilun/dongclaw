import type { components } from "@/api/generated/schema";

type S = components["schemas"];
export type Audit = S["com.dongclaw.backend.module.audit.model.PointCostAuditModels.AuditResponse"];
export type AuditDetail = S["com.dongclaw.backend.module.audit.model.PointCostAuditModels.DetailResponse"];
export type AuditItem = S["com.dongclaw.backend.module.audit.model.PointCostAuditModels.ItemResponse"];
export type AuditPage = S["com.dongclaw.backend.common.api.PageResultCom.dongclaw.backend.module.audit.model.PointCostAuditModels.AuditResponse"];
export type AuditItemPage = S["com.dongclaw.backend.common.api.PageResultCom.dongclaw.backend.module.audit.model.PointCostAuditModels.ItemResponse"];
export type MismatchType = NonNullable<AuditItem["mismatchType"]>;
export type ItemStatus = NonNullable<AuditItem["status"]>;

export const mismatchLabels: Record<MismatchType, string> = {
  POINT_DEDUCTED_WITHOUT_UPSTREAM_COST: "已扣积分但无上游消耗",
  UPSTREAM_COST_WITHOUT_POINT_DEDUCTION: "有上游消耗但未扣积分",
  FAILED_TASK_POINT_NOT_REFUNDED: "失败任务积分未返还",
  UPSTREAM_DUPLICATE_CHARGE: "上游重复扣费",
  TASK_SETTLED_TWICE: "任务重复结算",
  AMOUNT_MISMATCH: "结算金额不一致",
  TASK_COMPLETED_BUT_POINT_STILL_HELD: "任务完成但积分仍预留",
};

export const mismatchOptions = Object.entries(mismatchLabels).map(([value, label]) => ({
  value: value as MismatchType,
  label,
}));

export function mismatchLabel(value: unknown): string {
  return typeof value === "string" && value in mismatchLabels
    ? mismatchLabels[value as MismatchType]
    : "未知差异";
}

export const itemStatusOptions: readonly { readonly value: ItemStatus; readonly label: string }[] = [
  { value: "OPEN", label: "待处理" },
  { value: "RESOLVED", label: "已解决" },
  { value: "IGNORED", label: "已确认忽略" },
];

export function statusTone(status?: string): "success" | "warning" | "danger" | "info" {
  if (status === "COMPLETED" || status === "RESOLVED") return "success";
  if (status === "FAILED") return "danger";
  if (status === "RUNNING" || status === "COMPLETED_WITH_MISMATCH" || status === "OPEN") return "warning";
  return "info";
}

export function yesterday(): string {
  const date = new Date();
  date.setDate(date.getDate() - 1);
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}
