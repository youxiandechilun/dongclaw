import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type MessageConfig = S["com.dongclaw.backend.module.message.model.response.MessageConfigurationResponse"];
type MessageProvider = S["com.dongclaw.backend.module.message.model.response.MessageProviderResponse"];
type MessageTemplate = S["com.dongclaw.backend.module.message.model.response.MessageTemplateResponse"];
type MessageDelivery = S["com.dongclaw.backend.module.message.model.response.MessageDeliveryResponse"];

export const messagingDefinitions: readonly ResourceDefinition[] = [
  {
    key: "messages",
    title: "消息与验证码",
    description: "维护短信服务配置、验证码模板、真实发送记录、成本与发送成功率。",
    notice: "手机号只显示脱敏值，服务凭据只保存安全引用，不在页面回显明文。",
    primaryAction: "创建消息配置草稿",
    views: [
      {
        key: "configurations",
        label: "配置版本",
        columns: ["配置编号", "服务商", "渠道类型", "短信签名", "登录模板", "测试号码", "单价", "最近校验", "配置版本", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/message-provider-configurations", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<MessageConfig>(r, "消息配置加载失败。", (i) => ({
            id: fallback(i.configurationId),
            cells: [
              fallback(i.configurationId),
              fallback(i.providerName ?? i.providerCode),
              fallback(i.channelType),
              fallback(i.smsSignature),
              fallback(i.loginTemplateCode),
              fallback(i.testPhoneNumberMasked),
              formatFen(i.unitCostMicrosYuan),
              formatDateTime(i.lastValidatedAt),
              fallback(i.configurationVersion),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "providers",
        label: "服务商",
        columns: ["服务商编号", "名称", "渠道", "短信签名", "登录模板", "今日发送", "今日成功", "成功率基点", "估算成本", "配置版本", "更新时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/message-providers", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<MessageProvider>(r, "消息服务商加载失败。", (i) => ({
            id: fallback(i.providerId),
            cells: [
              fallback(i.providerCode),
              fallback(i.name),
              fallback(i.channelType),
              fallback(i.signature),
              fallback(i.loginTemplateCode),
              formatInteger(i.todayDeliveries),
              formatInteger(i.todaySuccessfulDeliveries),
              formatInteger(i.successRateBasisPoints),
              formatFen(i.estimatedCostMicrosYuan),
              fallback(i.configurationVersion),
              formatDateTime(i.updatedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "templates",
        label: "验证码模板",
        columns: ["模板编号", "用途", "服务商模板码", "短信签名", "审核状态", "服务商状态", "校验消息", "最近校验", "更新时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/message-templates", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<MessageTemplate>(r, "消息模板加载失败。", (i) => ({
            id: fallback(i.templateId),
            cells: [
              fallback(i.templateId),
              fallback(i.purpose),
              fallback(i.providerTemplateCode),
              fallback(i.smsSignature),
              fallback(i.reviewStatus),
              fallback(i.providerStatusCode),
              fallback(i.validationMessage),
              formatDateTime(i.lastValidatedAt),
              formatDateTime(i.updatedAt),
            ],
            status: fallback(i.reviewStatus),
            statusTone: toneOf(i.reviewStatus),
          }));
        },
      },
      {
        key: "deliveries",
        label: "发送记录",
        columns: ["发送编号", "服务商", "用途", "脱敏收件人", "服务商请求号", "服务商消息号", "结果码", "结果说明", "估算成本", "请求编号", "发送时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/message-deliveries", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "createdAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<MessageDelivery>(r, "消息发送记录加载失败。", (i) => ({
            id: fallback(i.deliveryId),
            cells: [
              fallback(i.deliveryId),
              fallback(i.providerCode),
              fallback(i.purpose),
              fallback(i.recipientMasked),
              fallback(i.providerRequestId),
              fallback(i.providerMessageId),
              fallback(i.providerResultCode),
              fallback(i.providerResultMessage),
              formatFen(i.estimatedCostMicrosYuan),
              fallback(i.requestId),
              formatDateTime(i.sentAt ?? i.createdAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
];
