import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type Channel = S["com.dongclaw.backend.module.channel.model.response.ChannelResponses.AdminListItem"];
type Binding = S["com.dongclaw.backend.module.channel.model.response.ChannelResponses.AdminBinding"];
type ChannelTask = S["com.dongclaw.backend.module.channel.model.response.ChannelResponses.TaskMetadata"];

export const channelDefinitions: readonly ResourceDefinition[] = [
  {
    key: "channels",
    title: "手机聊天渠道",
    description: "监控飞书、钉钉、QQ、微信公众号/服务号和企业微信官方渠道连接、用户绑定与任务元数据。",
    notice: "管理员不能按昵称手工绑定用户，也不提供平台安装授权二维码或客户自建应用接入。",
    primaryAction: "创建渠道草稿",
    views: [
      {
        key: "channels",
        label: "渠道总览",
        columns: ["渠道编号", "名称", "平台", "环境", "回调状态", "消息权限", "最近校验", "最近收取", "最近发送", "在线客户端", "版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/chat-channels", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Channel>(r, "手机聊天渠道加载失败。", (i) => ({
            id: fallback(i.channelId),
            cells: [
              fallback(i.channelId),
              fallback(i.name),
              fallback(i.platform),
              fallback(i.environment),
              fallback(i.callbackStatus),
              i.messagePermissions?.join("、") ?? "暂不可用",
              formatDateTime(i.lastValidatedAt),
              formatDateTime(i.lastReceivedAt),
              formatDateTime(i.lastSentAt),
              formatInteger(i.onlineClients),
              fallback(i.version),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "bindings",
        label: "用户绑定",
        columns: ["绑定编号", "用户编号", "渠道", "平台", "脱敏身份", "风险状态", "最后使用", "绑定时间", "更新时间", "版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/chat-bindings", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Binding>(r, "渠道绑定加载失败。", (i) => ({
            id: fallback(i.bindingId),
            cells: [
              fallback(i.bindingId),
              fallback(i.userId),
              fallback(i.channelName ?? i.channelId),
              fallback(i.platform),
              fallback(i.maskedIdentity),
              fallback(i.riskStatus),
              formatDateTime(i.lastUsedAt),
              formatDateTime(i.boundAt),
              formatDateTime(i.updatedAt),
              fallback(i.version),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/product/channels/bindings/${i.bindingId}`,
          }));
        },
      },
      {
        key: "tasks",
        label: "任务记录",
        columns: ["任务编号", "用户编号", "平台", "渠道", "助手", "AI 任务", "来源", "预计积分", "结算积分", "耗时", "错误码", "创建时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/chat-tasks", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "createdAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<ChannelTask>(r, "手机任务记录加载失败。", (i) => ({
            id: fallback(i.taskId),
            cells: [
              fallback(i.taskId),
              fallback(i.userId),
              fallback(i.platform),
              fallback(i.channelName ?? i.channelId),
              fallback(i.assistantId),
              fallback(i.aiTaskId),
              fallback(i.sourceType),
              formatInteger(i.estimatedPoints),
              formatInteger(i.settledPoints),
              `${fallback(i.durationMs)} ms`,
              fallback(i.errorCode),
              formatDateTime(i.createdAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/product/channels/tasks/${i.taskId}`,
          }));
        },
      },
    ],
  },
];
