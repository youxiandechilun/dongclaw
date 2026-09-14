import { api } from "@/api/core/http";
import { ApiError, unwrap } from "@/api/core/errors";
import type { components } from "@/api/generated/schema";
import { toneOf } from "@/pages/resources/display";
import { fallback, formatDateTime } from "@/utils/format";
import type { DetailAction, DetailData } from "../detail-types";
import { reasonField, required } from "./common";

type S = components["schemas"];
type ExceptionDetail = S["com.dongclaw.backend.module.exception.model.ExceptionModels.Detail"];
type ActionRequest = S["com.dongclaw.backend.module.exception.model.ExceptionModels.ActionRequest"];

function requireOk(status: number, message: string): void {
  if (status >= 400) throw new ApiError({ status, code: "EXCEPTION_OPERATION_FAILED", message });
}

async function executeAction(
  endpoint: "resolve" | "ignore" | "watch",
  exceptionId: string,
  version: string,
  reason: string,
): Promise<void> {
  const body = { version, reason } satisfies ActionRequest;
  const result =
    endpoint === "resolve"
      ? await api.POST("/api/admin/v1/exceptions/{exceptionId}/resolve", { params: { path: { exceptionId } }, body })
      : endpoint === "ignore"
        ? await api.POST("/api/admin/v1/exceptions/{exceptionId}/ignore", { params: { path: { exceptionId } }, body })
        : await api.POST("/api/admin/v1/exceptions/{exceptionId}/watch", { params: { path: { exceptionId } }, body });
  requireOk(result.response.status, "异常处理失败。");
}

function action(
  endpoint: "resolve" | "ignore" | "watch",
  exceptionId: string,
  version: string,
): DetailAction {
  const labels = { resolve: "标记解决", ignore: "忽略异常", watch: "标记观察" } as const;
  const descriptions = {
    resolve: "确认异常已经按真实业务记录处理完成。",
    ignore: "确认该异常无需处理，并保留忽略依据。",
    watch: "暂不结束异常，将其标记为持续观察。",
  } as const;
  return {
    key: endpoint,
    label: labels[endpoint],
    description: descriptions[endpoint],
    recovery: "处理前后状态、原因、管理员和时间均保留在处理记录中。",
    tone: endpoint === "resolve" ? "primary" : endpoint === "ignore" ? "danger" : "warning",
    confirmationText: endpoint === "ignore" ? exceptionId : undefined,
    fields: [reasonField()],
    execute: (values) => executeAction(endpoint, exceptionId, version, required(values, "reason", "操作原因")),
  };
}

function availableActions(item: ExceptionDetail, exceptionId: string): readonly DetailAction[] {
  const version = fallback(item.version);
  if (item.status === "OPEN") return [action("resolve", exceptionId, version), action("watch", exceptionId, version), action("ignore", exceptionId, version)];
  if (item.status === "PROCESSING" || item.status === "WATCHING") return [action("resolve", exceptionId, version), action("ignore", exceptionId, version)];
  return [];
}

export async function loadException(exceptionId: string): Promise<DetailData> {
  const result = await api.GET("/api/admin/v1/exceptions/{exceptionId}", { params: { path: { exceptionId } } });
  requireOk(result.response.status, "异常详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return {
    id: exceptionId,
    title: "异常详情",
    description: "异常中心是可处理工作队列；每次动作必须填写真实原因并使用最新乐观锁版本。",
    status: fallback(item.status),
    statusTone: toneOf(item.status),
    backPath: "/exceptions",
    sections: [
      {
        title: "异常信息",
        items: [
          { label: "异常类型", value: fallback(item.type) },
          { label: "级别", value: fallback(item.level) },
          { label: "关联对象类型", value: fallback(item.relatedObjectType) },
          { label: "关联对象编号", value: fallback(item.relatedObjectId) },
          { label: "影响范围", value: fallback(item.impact) },
          { label: "建议操作", value: fallback(item.suggestedAction) },
          { label: "证据编号", value: fallback(item.evidenceCode) },
          { label: "发生时间", value: formatDateTime(item.occurredAt) },
          { label: "资源版本", value: fallback(item.version) },
        ],
      },
      {
        title: "处理记录",
        items: (item.actions ?? []).map((record, index) => ({
          label: `记录 ${index + 1}`,
          value: `${fallback(record.actionType)} · ${fallback(record.previousStatus)} → ${fallback(record.resultingStatus)} · ${fallback(record.reason)} · ${fallback(record.administratorId)} · ${formatDateTime(record.createdAt)}`,
        })),
      },
    ],
    actions: availableActions(item, exceptionId),
  };
}
