import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, dateOnly, dateTime, ensureAction, optional, optionalNumber, required, requireRow } from "../core/shared";
import { connectionOptions, credentialOptions, modelOptions, routeOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type ConnectionUpdate = S["com.dongclaw.backend.module.ai.model.request.connection.AiConnectionUpdateRequest"];
type ModelUpdate = S["com.dongclaw.backend.module.ai.model.request.model.AiModelUpdateRequest"];
type RouteUpdate = S["com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteUpdateRequest"];
type RuleUpdate = S["com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleUpdateRequest"];
type PriceUpdate = S["com.dongclaw.backend.module.ai.model.request.price.AiModelPriceUpdateRequest"];

const editConnection: ResourceAction = {
  key: "edit-connection",
  label: "编辑连接草稿",
  description: "读取最新连接草稿和凭据引用后修改；API Key 明文不会回读。",
  recovery: "版本冲突保留输入；生效连接通过恢复为新草稿调整。",
  tone: "primary",
  fields: [
    { key: "displayName", label: "显示名称", placeholder: "运营名称", required: true },
    {
      key: "protocol",
      label: "兼容协议",
      placeholder: "选择协议",
      type: "select",
      required: true,
      options: [
        { label: "OpenAI 兼容", value: "OPENAI_COMPATIBLE" },
        { label: "Anthropic 兼容", value: "ANTHROPIC_COMPATIBLE" },
      ],
    },
    { key: "baseUri", label: "基础地址", placeholder: "真实 HTTPS API 地址", required: true },
    { key: "apiKeyCredentialId", label: "访问凭据", placeholder: "选择 AI 服务凭据", type: "select", required: true, loadOptions: () => credentialOptions(["AI_SERVICE_API_KEY"]) },
    { key: "validationModelIdentifier", label: "校验模型标识", placeholder: "真实模型标识", required: true },
    { key: "requestTimeoutMs", label: "请求超时（毫秒）", placeholder: "可选", type: "number" },
    { key: "maximumConcurrency", label: "最大并发", placeholder: "可选", type: "number" },
    { key: "warningBalanceMinor", label: "余额预警最小单位", placeholder: "可选", type: "number" },
    { key: "currency", label: "币种", placeholder: "可选" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const configurationId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/ai-service-connections/{configurationId}", { params: { path: { configurationId } } }), "AI 连接详情加载失败。");
    return new Map([
      ["displayName", item.displayName ?? ""],
      ["protocol", item.protocol ?? ""],
      ["baseUri", item.baseUri ?? ""],
      ["apiKeyCredentialId", item.apiKeyCredentialId ?? ""],
      ["validationModelIdentifier", item.validationModelIdentifier ?? ""],
      ["requestTimeoutMs", String(item.requestTimeoutMs ?? "")],
      ["maximumConcurrency", String(item.maximumConcurrency ?? "")],
      ["warningBalanceMinor", item.warningBalanceMinor ?? ""],
      ["currency", item.currency ?? ""],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const configurationId = requireRow(row).id;
    const protocol = required(values, "protocol", "兼容协议");
    if (protocol !== "OPENAI_COMPATIBLE" && protocol !== "ANTHROPIC_COMPATIBLE") throw new Error("兼容协议无效。");
    const body = {
      displayName: required(values, "displayName", "显示名称"),
      protocol,
      baseUri: required(values, "baseUri", "基础地址"),
      apiKeyCredentialId: required(values, "apiKeyCredentialId", "访问凭据"),
      validationModelIdentifier: required(values, "validationModelIdentifier", "校验模型标识"),
      requestTimeoutMs: optionalNumber(values, "requestTimeoutMs"),
      maximumConcurrency: optionalNumber(values, "maximumConcurrency"),
      warningBalanceMinor: optionalNumber(values, "warningBalanceMinor"),
      currency: optional(values, "currency"),
      version: required(values, "version", "资源版本"),
    } satisfies ConnectionUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/ai-service-connections/{configurationId}", { params: { path: { configurationId } }, body }), "AI 连接草稿更新失败。");
  },
};

const editModel: ResourceAction = {
  key: "edit-model",
  label: "编辑模型草稿",
  description: "修改未启用模型的连接、供应商标识、能力和用量上限。",
  recovery: "版本冲突不会覆盖新数据；活动模型需停用或创建新版本后调整。",
  tone: "primary",
  fields: [
    { key: "connectionConfigurationId", label: "所属连接", placeholder: "选择 AI 服务连接", type: "select", required: true, loadOptions: connectionOptions },
    { key: "displayName", label: "显示名称", placeholder: "管理端名称", required: true },
    { key: "providerModelIdentifier", label: "供应商模型标识", placeholder: "真实模型标识", required: true },
    { key: "textGeneration", label: "文本生成", placeholder: "", type: "switch" },
    { key: "imageUnderstanding", label: "图片理解", placeholder: "", type: "switch" },
    { key: "imageGeneration", label: "图片生成", placeholder: "", type: "switch" },
    { key: "videoGeneration", label: "视频生成", placeholder: "", type: "switch" },
    { key: "toolCalling", label: "工具调用", placeholder: "", type: "switch" },
    { key: "maximumInputUnits", label: "最大输入用量", placeholder: "可选", type: "number" },
    { key: "maximumOutputUnits", label: "最大输出用量", placeholder: "可选", type: "number" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR" || row.status === "DISABLED",
  async initialValues(row) {
    const modelId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/models/{modelId}", { params: { path: { modelId } } }), "模型详情加载失败。");
    return new Map([
      ["connectionConfigurationId", item.connectionConfigurationId ?? ""],
      ["displayName", item.displayName ?? ""],
      ["providerModelIdentifier", item.providerModelIdentifier ?? ""],
      ["textGeneration", String(item.textGeneration ?? false)],
      ["imageUnderstanding", String(item.imageUnderstanding ?? false)],
      ["imageGeneration", String(item.imageGeneration ?? false)],
      ["videoGeneration", String(item.videoGeneration ?? false)],
      ["toolCalling", String(item.toolCalling ?? false)],
      ["maximumInputUnits", item.maximumInputUnits ?? ""],
      ["maximumOutputUnits", item.maximumOutputUnits ?? ""],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const modelId = requireRow(row).id;
    const body = {
      connectionConfigurationId: required(values, "connectionConfigurationId", "所属连接"),
      displayName: required(values, "displayName", "显示名称"),
      providerModelIdentifier: required(values, "providerModelIdentifier", "供应商模型标识"),
      textGeneration: booleanValue(values, "textGeneration"),
      imageUnderstanding: booleanValue(values, "imageUnderstanding"),
      imageGeneration: booleanValue(values, "imageGeneration"),
      videoGeneration: booleanValue(values, "videoGeneration"),
      toolCalling: booleanValue(values, "toolCalling"),
      maximumInputUnits: optionalNumber(values, "maximumInputUnits"),
      maximumOutputUnits: optionalNumber(values, "maximumOutputUnits"),
      version: required(values, "version", "资源版本"),
    } satisfies ModelUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/models/{modelId}", { params: { path: { modelId } }, body }), "模型草稿更新失败。");
  },
};

const editRoute: ResourceAction = {
  key: "edit-route",
  label: "编辑路由草稿",
  description: "修改场景路由草稿的能力、主备模型、重试和超时。",
  recovery: "历史任务继续保留原路由版本；版本冲突不会覆盖新数据。",
  tone: "primary",
  fields: [
    {
      key: "requiredCapability",
      label: "所需能力",
      placeholder: "选择能力",
      type: "select",
      required: true,
      options: [
        { label: "文本生成", value: "TEXT_GENERATION" },
        { label: "图片理解", value: "IMAGE_UNDERSTANDING" },
        { label: "图片生成", value: "IMAGE_GENERATION" },
        { label: "视频生成", value: "VIDEO_GENERATION" },
        { label: "工具调用", value: "TOOL_CALLING" },
      ],
    },
    { key: "primaryModelId", label: "主模型", placeholder: "选择主模型", type: "select", required: true, loadOptions: modelOptions },
    { key: "fallbackModelId", label: "备用模型", placeholder: "选择备用模型（可选）", type: "select", loadOptions: modelOptions },
    { key: "maximumRetries", label: "最大重试", placeholder: "可选", type: "number" },
    { key: "taskTimeoutSeconds", label: "任务超时秒数", placeholder: "可选", type: "number" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const routeId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/scene-routes/{routeId}", { params: { path: { routeId } } }), "场景路由详情加载失败。");
    return new Map([
      ["requiredCapability", item.requiredCapability ?? ""],
      ["primaryModelId", item.primaryModelId ?? ""],
      ["fallbackModelId", item.fallbackModelId ?? ""],
      ["maximumRetries", String(item.maximumRetries ?? "")],
      ["taskTimeoutSeconds", String(item.taskTimeoutSeconds ?? "")],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const routeId = requireRow(row).id;
    const capability = required(values, "requiredCapability", "所需能力");
    const body = {
      requiredCapability: capability as RouteUpdate["requiredCapability"],
      primaryModelId: required(values, "primaryModelId", "主模型"),
      fallbackModelId: optional(values, "fallbackModelId"),
      maximumRetries: optionalNumber(values, "maximumRetries"),
      taskTimeoutSeconds: optionalNumber(values, "taskTimeoutSeconds"),
      version: required(values, "version", "资源版本"),
    } satisfies RouteUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/scene-routes/{routeId}", { params: { path: { routeId } }, body }), "场景路由草稿更新失败。");
  },
};

const editRule: ResourceAction = {
  key: "edit-rule",
  label: "编辑积分规则草稿",
  description: "修改面向用户的积分预留和结算规则，不改写成本参考价。",
  recovery: "历史任务保留原积分规则版本；版本冲突不会覆盖新数据。",
  tone: "primary",
  fields: [
    { key: "displayName", label: "规则名称", placeholder: "例如：文档工作标准积分规则", required: true },
    { key: "sceneCode", label: "适用场景", placeholder: "选择已发布场景", type: "select", required: true, loadOptions: () => routeOptions("code") },
    { key: "reservedPoints", label: "预留积分", placeholder: "整数", type: "number", required: true },
    { key: "basePoints", label: "基础积分", placeholder: "整数", type: "number", required: true },
    { key: "inputUnitsPerPoint", label: "每积分输入用量", placeholder: "可选", type: "number" },
    { key: "outputUnitsPerPoint", label: "每积分输出用量", placeholder: "可选", type: "number" },
    { key: "imagePoints", label: "每图积分", placeholder: "可选", type: "number" },
    { key: "videoSecondPoints", label: "视频每秒积分", placeholder: "可选", type: "number" },
    { key: "maximumSettledPoints", label: "最高结算积分", placeholder: "整数", type: "number", required: true },
    { key: "failureChargePoints", label: "失败扣除积分", placeholder: "整数", type: "number", required: true },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const ruleId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/point-billing-rules/{ruleId}", { params: { path: { ruleId } } }), "积分规则详情加载失败。");
    return new Map([
      ["displayName", item.displayName ?? ""],
      ["sceneCode", item.sceneCode ?? ""],
      ["reservedPoints", item.reservedPoints ?? ""],
      ["basePoints", item.basePoints ?? ""],
      ["inputUnitsPerPoint", item.inputUnitsPerPoint ?? ""],
      ["outputUnitsPerPoint", item.outputUnitsPerPoint ?? ""],
      ["imagePoints", item.imagePoints ?? ""],
      ["videoSecondPoints", item.videoSecondPoints ?? ""],
      ["maximumSettledPoints", item.maximumSettledPoints ?? ""],
      ["failureChargePoints", item.failureChargePoints ?? ""],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const ruleId = requireRow(row).id;
    const body = {
      displayName: required(values, "displayName", "规则名称"),
      sceneCode: required(values, "sceneCode", "适用场景"),
      reservedPoints: required(values, "reservedPoints", "预留积分"),
      basePoints: required(values, "basePoints", "基础积分"),
      inputUnitsPerPoint: optional(values, "inputUnitsPerPoint"),
      outputUnitsPerPoint: optional(values, "outputUnitsPerPoint"),
      imagePoints: optional(values, "imagePoints"),
      videoSecondPoints: optional(values, "videoSecondPoints"),
      maximumSettledPoints: required(values, "maximumSettledPoints", "最高结算积分"),
      failureChargePoints: required(values, "failureChargePoints", "失败扣除积分"),
      version: required(values, "version", "资源版本"),
    } satisfies RuleUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/point-billing-rules/{ruleId}", { params: { path: { ruleId } }, body }), "积分规则草稿更新失败。");
  },
};

const editPrice: ResourceAction = {
  key: "edit-price",
  label: "编辑成本参考价",
  description: "修改未发布成本参考价，不影响面向用户的积分规则。",
  recovery: "历史用量保留原成本依据；版本冲突不会覆盖新数据。",
  tone: "primary",
  fields: [
    { key: "currency", label: "币种", placeholder: "CNY 或 USD", required: true },
    { key: "inputCostPerMillionMinor", label: "输入每百万成本", placeholder: "可选", type: "number" },
    { key: "outputCostPerMillionMinor", label: "输出每百万成本", placeholder: "可选", type: "number" },
    { key: "imageCostMinor", label: "单图成本", placeholder: "可选", type: "number" },
    { key: "videoSecondCostMinor", label: "视频每秒成本", placeholder: "可选", type: "number" },
    { key: "effectiveAt", label: "生效日期", placeholder: "选择日期", type: "date" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT",
  async initialValues(row) {
    const priceVersionId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/model-price-versions/{priceVersionId}", { params: { path: { priceVersionId } } }), "成本参考价详情加载失败。");
    return new Map([
      ["currency", item.currency ?? ""],
      ["inputCostPerMillionMinor", item.inputCostPerMillionMinor ?? ""],
      ["outputCostPerMillionMinor", item.outputCostPerMillionMinor ?? ""],
      ["imageCostMinor", item.imageCostMinor ?? ""],
      ["videoSecondCostMinor", item.videoSecondCostMinor ?? ""],
      ["effectiveAt", dateOnly(item.effectiveAt)],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const priceVersionId = requireRow(row).id;
    const body = {
      currency: required(values, "currency", "币种"),
      inputCostPerMillionMinor: optional(values, "inputCostPerMillionMinor"),
      outputCostPerMillionMinor: optional(values, "outputCostPerMillionMinor"),
      imageCostMinor: optional(values, "imageCostMinor"),
      videoSecondCostMinor: optional(values, "videoSecondCostMinor"),
      effectiveAt: dateTime(values, "effectiveAt"),
      version: required(values, "version", "资源版本"),
    } satisfies PriceUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/model-price-versions/{priceVersionId}", { params: { path: { priceVersionId } }, body }), "成本参考价更新失败。");
  },
};

export const aiEditActionMap: PageActionMap = {
  "ai-services": {
    connections: { rowActions: [editConnection] },
    models: { rowActions: [editModel] },
    routes: { rowActions: [editRoute] },
    rules: { rowActions: [editRule] },
    prices: { rowActions: [editPrice] },
  },
};
