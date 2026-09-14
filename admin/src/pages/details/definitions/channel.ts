import { api } from "@/api/core/http";
import { ApiError, unwrap } from "@/api/core/errors";
import { toneOf } from "@/pages/resources/display";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import type { DetailData, DetailPair } from "../detail-types";

function requireOk(status: number, message: string): void {
  if (status >= 400) throw new ApiError({ status, code: "CHANNEL_DETAIL_FAILED", message });
}

function detail(id: string, title: string, status: string, items: readonly DetailPair[]): DetailData {
  return {
    id,
    title,
    description: "仅展示渠道使用元数据，不返回手机聊天正文、附件内容或平台凭据明文。",
    status,
    statusTone: toneOf(status),
    backPath: "/product/channels",
    sections: [{ title: "渠道业务详情", items }],
    actions: [],
  };
}

export async function loadChatBinding(bindingId: string): Promise<DetailData> {
  const result = await api.GET("/api/admin/v1/chat-bindings/{bindingId}", { params: { path: { bindingId } } });
  requireOk(result.response.status, "手机聊天绑定详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return detail(bindingId, `渠道绑定 ${bindingId}`, fallback(item.status), [
    { label: "用户编号", value: fallback(item.userId) },
    { label: "渠道编号", value: fallback(item.channelId) },
    { label: "渠道名称", value: fallback(item.channelName) },
    { label: "平台", value: fallback(item.platform) },
    { label: "脱敏平台身份", value: fallback(item.maskedIdentity) },
    { label: "风险状态", value: fallback(item.riskStatus) },
    { label: "绑定时间", value: formatDateTime(item.boundAt) },
    { label: "最后使用", value: formatDateTime(item.lastUsedAt) },
    { label: "更新时间", value: formatDateTime(item.updatedAt) },
    { label: "资源版本", value: fallback(item.version) },
  ]);
}

export async function loadChatTask(taskId: string): Promise<DetailData> {
  const result = await api.GET("/api/admin/v1/chat-tasks/{taskId}", { params: { path: { taskId } } });
  requireOk(result.response.status, "手机聊天任务详情加载失败。");
  const item = unwrap(result.data, result.response.status);
  return detail(taskId, `手机聊天任务 ${taskId}`, fallback(item.status), [
    { label: "用户编号", value: fallback(item.userId) },
    { label: "绑定编号", value: fallback(item.bindingId) },
    { label: "渠道编号", value: fallback(item.channelId) },
    { label: "平台", value: fallback(item.platform) },
    { label: "渠道名称", value: fallback(item.channelName) },
    { label: "在线会话编号", value: fallback(item.presenceSessionId) },
    { label: "来源类型", value: fallback(item.sourceType) },
    { label: "内容摘要", value: fallback(item.contentSha256) },
    { label: "助手编号", value: fallback(item.assistantId) },
    { label: "AI 任务编号", value: fallback(item.aiTaskId) },
    { label: "预计积分", value: formatInteger(item.estimatedPoints) },
    { label: "结算积分", value: formatInteger(item.settledPoints) },
    { label: "执行耗时", value: `${fallback(item.durationMs)} ms` },
    { label: "错误代码", value: fallback(item.errorCode) },
    { label: "客户端确认", value: formatDateTime(item.clientConfirmedAt) },
    { label: "开始时间", value: formatDateTime(item.startedAt) },
    { label: "完成时间", value: formatDateTime(item.completedAt) },
    { label: "资源版本", value: fallback(item.version) },
  ]);
}
