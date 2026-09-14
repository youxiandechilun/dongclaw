import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, dateTime, ensureAction, generatedTechnicalKey, optional, optionalNumber, required } from "../core/shared";
import { connectionOptions, credentialOptions, modelOptions, routeOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type ConnectionCreate = S["com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest"];
type ModelCreate = S["com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest"];
type RouteCreate = S["com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest"];
type RuleCreate = S["com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest"];
type PriceCreate = S["com.dongclaw.backend.module.ai.model.request.price.AiModelPriceCreateRequest"];

const createConnection: ResourceAction = {
  key: "create-connection",
  label: "创建连接草稿",
  description: "创建 OpenAI 或 Anthropic 兼容连接草稿；API Key 只使用不可回读的安全凭据编号。",
  recovery: "未发布草稿不参与任务路由；历史连接可以恢复为新草稿。",
  tone: "primary",
  fields: [
    { key: "displayName", label: "显示名称", placeholder: "运营可识别名称", required: true },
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
    { key: "apiKeyCredentialId", label: "访问凭据", placeholder: "选择已安全保存的 AI 服务凭据", type: "select", required: true, loadOptions: () => credentialOptions(["AI_SERVICE_API_KEY"]) },
    { key: "validationModelIdentifier", label: "校验模型标识", placeholder: "真实存在的最小能力模型", required: true },
    { key: "requestTimeoutMs", label: "请求超时（毫秒）", placeholder: "例如 60000", type: "number" },
    { key: "maximumConcurrency", label: "最大并发", placeholder: "例如 5", type: "number" },
    { key: "warningBalanceMinor", label: "余额预警最小单位", placeholder: "可选", type: "number" },
    { key: "currency", label: "币种", placeholder: "例如 CNY 或 USD" },
  ],
  initialValues: async () => new Map([["connectionKey", generatedTechnicalKey("AI_CONNECTION")]]),
  async execute(values) {
    const protocol = required(values, "protocol", "兼容协议");
    if (protocol !== "OPENAI_COMPATIBLE" && protocol !== "ANTHROPIC_COMPATIBLE") throw new Error("兼容协议无效。");
    const body = {
      connectionKey: required(values, "connectionKey", "内部连接标识"),
      displayName: required(values, "displayName", "显示名称"),
      protocol,
      baseUri: required(values, "baseUri", "基础地址"),
      apiKeyCredentialId: required(values, "apiKeyCredentialId", "访问凭据"),
      validationModelIdentifier: required(values, "validationModelIdentifier", "校验模型标识"),
      requestTimeoutMs: optionalNumber(values, "requestTimeoutMs"),
      maximumConcurrency: optionalNumber(values, "maximumConcurrency"),
      warningBalanceMinor: optionalNumber(values, "warningBalanceMinor"),
      currency: optional(values, "currency"),
    } satisfies ConnectionCreate;
    ensureAction(await api.POST("/api/admin/v1/ai-service-connections", { body }), "AI 服务连接草稿创建失败。");
  },
};

const createModel: ResourceAction = {
  key: "create-model",
  label: "登记模型",
  description: "在指定连接配置下登记真实供应商模型及能力边界。",
  recovery: "未启用模型不进入场景路由；可校验后启用或停用。",
  tone: "primary",
  fields: [
    { key: "connectionConfigurationId", label: "所属连接", placeholder: "选择 AI 服务连接", type: "select", required: true, loadOptions: connectionOptions },
    { key: "displayName", label: "显示名称", placeholder: "管理端名称", required: true },
    { key: "providerModelIdentifier", label: "供应商模型标识", placeholder: "真实 API 模型标识", required: true },
    { key: "textGeneration", label: "文本生成", placeholder: "", type: "switch" },
    { key: "imageUnderstanding", label: "图片理解", placeholder: "", type: "switch" },
    { key: "imageGeneration", label: "图片生成", placeholder: "", type: "switch" },
    { key: "videoGeneration", label: "视频生成", placeholder: "", type: "switch" },
    { key: "toolCalling", label: "工具调用", placeholder: "", type: "switch" },
    { key: "maximumInputUnits", label: "最大输入用量", placeholder: "可选", type: "number" },
    { key: "maximumOutputUnits", label: "最大输出用量", placeholder: "可选", type: "number" },
  ],
  initialValues: async () => new Map([["modelKey", generatedTechnicalKey("AI_MODEL")]]),
  async execute(values) {
    const body = {
      modelKey: required(values, "modelKey", "内部模型标识"),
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
    } satisfies ModelCreate;
    ensureAction(await api.POST("/api/admin/v1/models", { body }), "AI 模型登记失败。");
  },
};

const createRoute: ResourceAction = {
  key: "create-route",
  label: "创建场景路由",
  description: "为业务场景创建主模型、备用模型和重试超时策略草稿。",
  recovery: "未发布路由不影响任务；历史任务继续保留创建时的路由版本。",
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
    { key: "maximumRetries", label: "最大重试次数", placeholder: "例如 2", type: "number" },
    { key: "taskTimeoutSeconds", label: "任务超时秒数", placeholder: "例如 300", type: "number" },
  ],
  initialValues: async () => new Map([["sceneCode", generatedTechnicalKey("SCENE")]]),
  async execute(values) {
    const capability = required(values, "requiredCapability", "所需能力");
    const allowed = ["TEXT_GENERATION", "IMAGE_UNDERSTANDING", "IMAGE_GENERATION", "VIDEO_GENERATION", "TOOL_CALLING"] as const;
    if (!allowed.includes(capability as (typeof allowed)[number])) throw new Error("所需能力无效。");
    const body = {
      sceneCode: required(values, "sceneCode", "内部场景标识"),
      requiredCapability: capability as RouteCreate["requiredCapability"],
      primaryModelId: required(values, "primaryModelId", "主模型"),
      fallbackModelId: optional(values, "fallbackModelId"),
      maximumRetries: optionalNumber(values, "maximumRetries"),
      taskTimeoutSeconds: optionalNumber(values, "taskTimeoutSeconds"),
    } satisfies RouteCreate;
    ensureAction(await api.POST("/api/admin/v1/scene-routes", { body }), "场景路由草稿创建失败。");
  },
};

const createRule: ResourceAction = {
  key: "create-rule",
  label: "创建积分规则",
  description: "创建面向用户积分结算的版本化规则，与上游成本参考价保持独立。",
  recovery: "未发布规则不参与结算；历史任务继续使用创建时记录的规则版本。",
  tone: "primary",
  fields: [
    { key: "displayName", label: "规则名称", placeholder: "例如：文档工作标准积分规则", required: true },
    { key: "sceneCode", label: "适用场景", placeholder: "选择已发布场景", type: "select", required: true, loadOptions: () => routeOptions("code") },
    { key: "reservedPoints", label: "预留积分", placeholder: "整数文本", type: "number", required: true },
    { key: "basePoints", label: "基础积分", placeholder: "整数文本", type: "number", required: true },
    { key: "inputUnitsPerPoint", label: "每积分输入用量", placeholder: "可选", type: "number" },
    { key: "outputUnitsPerPoint", label: "每积分输出用量", placeholder: "可选", type: "number" },
    { key: "imagePoints", label: "每图积分", placeholder: "可选", type: "number" },
    { key: "videoSecondPoints", label: "视频每秒积分", placeholder: "可选", type: "number" },
    { key: "maximumSettledPoints", label: "最高结算积分", placeholder: "整数文本", type: "number", required: true },
    { key: "failureChargePoints", label: "失败扣除积分", placeholder: "整数文本", type: "number", required: true },
  ],
  initialValues: async () => new Map([["ruleKey", generatedTechnicalKey("BILLING_RULE")]]),
  async execute(values) {
    const body = {
      ruleKey: required(values, "ruleKey", "内部规则标识"),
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
    } satisfies RuleCreate;
    ensureAction(await api.POST("/api/admin/v1/point-billing-rules", { body }), "积分规则草稿创建失败。");
  },
};

const createPrice: ResourceAction = {
  key: "create-price",
  label: "创建成本参考价",
  description: "登记上游模型成本参考版本，只用于运营核算，不直接替代用户积分规则。",
  recovery: "未发布价格不参与成本估算；历史用量仍保留当时价格依据。",
  tone: "primary",
  fields: [
    { key: "modelId", label: "适用模型", placeholder: "选择模型", type: "select", required: true, loadOptions: modelOptions },
    { key: "currency", label: "币种", placeholder: "例如 CNY 或 USD", required: true },
    { key: "inputCostPerMillionMinor", label: "输入每百万成本（最小货币单位）", placeholder: "可选", type: "number" },
    { key: "outputCostPerMillionMinor", label: "输出每百万成本", placeholder: "可选", type: "number" },
    { key: "imageCostMinor", label: "单图成本", placeholder: "可选", type: "number" },
    { key: "videoSecondCostMinor", label: "视频每秒成本", placeholder: "可选", type: "number" },
    { key: "effectiveAt", label: "生效日期", placeholder: "选择日期", type: "date" },
  ],
  async execute(values) {
    const body = {
      modelId: required(values, "modelId", "适用模型"),
      currency: required(values, "currency", "币种"),
      inputCostPerMillionMinor: optional(values, "inputCostPerMillionMinor"),
      outputCostPerMillionMinor: optional(values, "outputCostPerMillionMinor"),
      imageCostMinor: optional(values, "imageCostMinor"),
      videoSecondCostMinor: optional(values, "videoSecondCostMinor"),
      effectiveAt: dateTime(values, "effectiveAt"),
    } satisfies PriceCreate;
    ensureAction(await api.POST("/api/admin/v1/model-price-versions", { body }), "成本参考价草稿创建失败。");
  },
};

export const aiCreateActionMap: PageActionMap = {
  "ai-services": {
    connections: { actions: [createConnection] },
    models: { actions: [createModel] },
    routes: { actions: [createRoute] },
    rules: { actions: [createRule] },
    prices: { actions: [createPrice] },
  },
};
