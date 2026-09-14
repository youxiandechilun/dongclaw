import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type Connection = S["com.dongclaw.backend.module.ai.model.response.connection.AiConnectionResponse"];
type Model = S["com.dongclaw.backend.module.ai.model.response.model.AiModelResponse"];
type Route = S["com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse"];
type Rule = S["com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse"];
type Price = S["com.dongclaw.backend.module.ai.model.response.price.AiModelPriceResponse"];

const sceneLabels: Readonly<Record<string, string>> = {
  DOCUMENT_WORK: "文档工作",
  SPREADSHEET_WORK: "表格工作",
  FINANCE_WORK: "财务工作",
  CODE_WORK: "编程工作",
  PRESENTATION_WORK: "演示工作",
  RESEARCH_WORK: "研究工作",
  PLANNING_WORK: "策划工作",
  COMMUNICATION_WORK: "沟通工作",
  TRANSLATION_WORK: "翻译工作",
  CREATIVE_WORK: "创意工作",
  IMAGE_UNDERSTANDING: "图片理解",
  IMAGE_GENERATION: "图片生成",
  VIDEO_GENERATION: "视频生成",
};

const capabilityLabels: Readonly<Record<string, string>> = {
  TEXT_GENERATION: "文本生成",
  IMAGE_UNDERSTANDING: "图片理解",
  IMAGE_GENERATION: "图片生成",
  VIDEO_GENERATION: "视频生成",
};

const derivedSceneLabels = [
  ["_IMAGE_UNDERSTANDING", "图片理解"],
  ["_IMAGE_GENERATION", "图片生成"],
  ["_VIDEO_GENERATION", "视频生成"],
] as const;

function sceneLabel(sceneCode?: string): string {
  if (!sceneCode) return fallback(sceneCode);
  for (const [suffix, capability] of derivedSceneLabels) {
    if (!sceneCode.endsWith(suffix)) continue;
    const base = sceneCode.slice(0, -suffix.length);
    return `${sceneLabels[base] ?? fallback(base)} · ${capability}`;
  }
  return sceneLabels[sceneCode] ?? fallback(sceneCode);
}

export const aiServiceDefinitions: readonly ResourceDefinition[] = [
  {
    key: "ai-services",
    title: "AI 服务高级配置",
    description: "查看和调整接入中心自动生成的连接、模型、场景路由、积分规则与成本参考价。",
    notice: "通常无需在这里逐项创建。请优先使用 AI 服务接入中心；API Key 等安全凭据只写入不回读。",
    views: [
      {
        key: "connections",
        label: "连接账号",
        columns: ["配置编号", "连接名称", "协议", "基础地址", "凭据引用", "并发数", "预警余额", "币种", "最近校验", "配置版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/ai-service-connections", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Connection>(r, "AI 连接加载失败。", (i) => ({
            id: fallback(i.configurationId),
            cells: [
              fallback(i.configurationId),
              fallback(i.displayName),
              fallback(i.protocol),
              fallback(i.baseUri),
              fallback(i.apiKeyCredentialId),
              formatInteger(i.maximumConcurrency),
              formatFen(i.warningBalanceMinor),
              fallback(i.currency),
              formatDateTime(i.lastValidatedAt),
              fallback(i.configurationVersion),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            actionData: new Map([["connectionId", String(i.connectionId ?? "")]]),
          }));
        },
      },
      {
        key: "models",
        label: "模型目录",
        columns: ["模型编号", "显示名称", "供应商模型标识", "连接名称", "文本", "图片理解", "图片生成", "视频生成", "最大输入", "最大输出", "最近校验"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/models", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Model>(r, "模型目录加载失败。", (i) => ({
            id: fallback(i.modelId),
            cells: [
              fallback(i.modelId),
              fallback(i.displayName),
              fallback(i.providerModelIdentifier),
              fallback(i.connectionName),
              i.textGeneration ? "支持" : "—",
              i.imageUnderstanding ? "支持" : "—",
              i.imageGeneration ? "支持" : "—",
              i.videoGeneration ? "支持" : "—",
              formatInteger(i.maximumInputUnits),
              formatInteger(i.maximumOutputUnits),
              formatDateTime(i.lastValidatedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "routes",
        label: "场景路由",
        columns: ["路由编号", "场景", "主模型", "备用模型", "能力要求", "最大重试", "超时秒数", "路由版本", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/scene-routes", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Route>(r, "场景路由加载失败。", (i) => ({
            id: fallback(i.routeId),
            cells: [
              fallback(i.routeId),
              sceneLabel(i.sceneCode),
              fallback(i.primaryModelName ?? i.primaryModelId),
              fallback(i.fallbackModelName ?? i.fallbackModelId),
              capabilityLabels[i.requiredCapability ?? ""] ?? fallback(i.requiredCapability),
              formatInteger(i.maximumRetries),
              formatInteger(i.taskTimeoutSeconds),
              fallback(i.routeVersion),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "rules",
        label: "积分规则",
        columns: ["规则编号", "规则名称", "场景", "预留积分", "基础积分", "图片积分", "视频每秒积分", "最高结算", "失败扣除", "规则版本"],
        emptyTitle: "尚未配置积分规则",
        emptyDescription: "请先发布模型和场景路由，再创建对应的中文积分规则；规则发布后才能绑定官方 dong虾。",
        async load(p) {
          const r = await api.GET("/api/admin/v1/point-billing-rules", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Rule>(r, "积分规则加载失败。", (i) => ({
            id: fallback(i.ruleId),
            cells: [
              fallback(i.ruleId),
              fallback(i.displayName),
              sceneLabel(i.sceneCode),
              formatInteger(i.reservedPoints),
              formatInteger(i.basePoints),
              formatInteger(i.imagePoints),
              formatInteger(i.videoSecondPoints),
              formatInteger(i.maximumSettledPoints),
              formatInteger(i.failureChargePoints),
              fallback(i.ruleVersion),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "prices",
        label: "成本参考价",
        columns: ["价格版本编号", "模型", "币种", "输入/百万", "输出/百万", "单图成本", "视频每秒", "生效时间", "版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/model-price-versions", {
            params: { query: { pageNo: p.pageNo, pageSize: p.pageSize } },
          });
          return pageOf<Price>(r, "成本参考价加载失败。", (i) => ({
            id: fallback(i.priceVersionId),
            cells: [
              fallback(i.priceVersionId),
              fallback(i.modelName ?? i.modelId),
              fallback(i.currency),
              formatFen(i.inputCostPerMillionMinor),
              formatFen(i.outputCostPerMillionMinor),
              formatFen(i.imageCostMinor),
              formatFen(i.videoSecondCostMinor),
              formatDateTime(i.effectiveAt),
              fallback(i.priceVersion),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
];
