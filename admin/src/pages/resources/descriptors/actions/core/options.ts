import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceActionOption } from "../../../display";
import { dataOf } from "../../helpers";

type S = components["schemas"];
type Credential = S["com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse"];
type Connection = S["com.dongclaw.backend.module.ai.model.response.connection.AiConnectionResponse"];
type Model = S["com.dongclaw.backend.module.ai.model.response.model.AiModelResponse"];
type Route = S["com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse"];
type Rule = S["com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse"];
type LegalDocument = S["com.dongclaw.backend.module.content.model.ContentResponses.AdminLegal"];

const query = {
  pageNo: 1,
  pageSize: 100,
  sortBy: "updatedAt",
  sortDirection: "DESC" as const,
};

export async function credentialOptions(purposes?: readonly Credential["purpose"][]): Promise<readonly ResourceActionOption[]> {
  const result = await api.GET("/api/admin/v1/security/credentials", { params: { query } });
  return (dataOf(result, "安全凭据加载失败。").items ?? [])
    .filter((item: Credential) => item.status === "ACTIVE" && (!purposes || purposes.includes(item.purpose)))
    .map((item: Credential) => ({
      label: `${purposeLabel(item.purpose)} · ${item.maskedSummary ?? "已安全保存"}`,
      value: item.credentialId ?? "",
      description: item.expiresAt ? `到期：${item.expiresAt.slice(0, 10)}` : "长期有效",
    }))
    .filter((item) => item.value);
}

export async function connectionOptions(valueKind: "configuration" | "connection" = "configuration"): Promise<readonly ResourceActionOption[]> {
  const result = await api.GET("/api/admin/v1/ai-service-connections", { params: { query } });
  return (dataOf(result, "AI 服务连接加载失败。").items ?? [])
    .filter((item: Connection) => ["ACTIVE", "READY_TO_PUBLISH", "DRAFT"].includes(item.status ?? ""))
    .map((item: Connection) => ({
      label: item.displayName ?? "未命名连接",
      value: valueKind === "configuration" ? item.configurationId ?? "" : item.connectionId ?? "",
      description: `${protocolLabel(item.protocol)} · ${item.status ?? "未知状态"}`,
    }))
    .filter((item) => item.value);
}

export async function modelOptions(): Promise<readonly ResourceActionOption[]> {
  const result = await api.GET("/api/admin/v1/models", { params: { query } });
  return (dataOf(result, "AI 模型加载失败。").items ?? [])
    .filter((item: Model) => !["DISABLED", "ERROR"].includes(item.status ?? ""))
    .map((item: Model) => ({
      label: item.displayName ?? item.providerModelIdentifier ?? "未命名模型",
      value: item.modelId ?? "",
      description: `${item.connectionName ?? "未命名连接"} · ${item.status ?? "未知状态"}`,
    }))
    .filter((item) => item.value);
}

export async function routeOptions(valueKind: "id" | "code" = "id"): Promise<readonly ResourceActionOption[]> {
  const result = await api.GET("/api/admin/v1/scene-routes", { params: { query } });
  return (dataOf(result, "运行场景加载失败。").items ?? [])
    .filter((item: Route) => item.status === "ACTIVE")
    .map((item: Route) => ({
      label: `${item.primaryModelName ?? "未命名模型"} · ${capabilityLabel(item.requiredCapability)}`,
      value: valueKind === "id" ? item.routeId ?? "" : item.sceneCode ?? "",
      description: `超时 ${item.taskTimeoutSeconds ?? 0} 秒`,
    }))
    .filter((item) => item.value);
}

export async function billingRuleOptions(valueKind: "id" | "key" = "id"): Promise<readonly ResourceActionOption[]> {
  const result = await api.GET("/api/admin/v1/point-billing-rules", { params: { query } });
  return (dataOf(result, "积分规则加载失败。").items ?? [])
    .filter((item: Rule) => item.status === "ACTIVE")
    .map((item: Rule) => ({
      label: item.displayName ?? "未命名积分规则",
      value: valueKind === "id" ? item.ruleId ?? "" : item.ruleKey ?? "",
      description: `基础 ${item.basePoints ?? "0"} · 预留 ${item.reservedPoints ?? "0"} · 最高 ${item.maximumSettledPoints ?? "0"} 积分`,
    }))
    .filter((item) => item.value);
}

export async function legalAgreementOptions(): Promise<readonly ResourceActionOption[]> {
  const result = await api.GET("/api/admin/v1/legal-documents", { params: { query } });
  return (dataOf(result, "用户协议加载失败。").items ?? [])
    .filter((item: LegalDocument) => item.status === "PUBLISHED")
    .map((item: LegalDocument) => ({
      label: `${item.title ?? "未命名协议"} · ${item.version ?? "当前版本"}`,
      value: item.documentKey && item.version ? `${item.documentKey}=${item.version}` : "",
      description: item.effectiveAt ? `生效：${item.effectiveAt.slice(0, 10)}` : undefined,
    }))
    .filter((item) => item.value);
}

function purposeLabel(purpose?: Credential["purpose"]): string {
  const labels: Record<NonNullable<Credential["purpose"]>, string> = {
    MESSAGE_PROVIDER_SECRET: "消息服务凭据",
    SMTP_PASSWORD: "邮件服务凭据",
    WECHAT_APP_SECRET: "微信应用凭据",
    PAYMENT_PRIVATE_KEY: "支付私钥",
    PAYMENT_API_SECRET: "支付接口密钥",
    ELECTRONIC_INVOICE_PROVIDER_SECRET: "电子发票凭据",
    AI_SERVICE_API_KEY: "AI 服务凭据",
    CHAT_CHANNEL_SECRET: "聊天渠道凭据",
  };
  return purpose ? labels[purpose] : "安全凭据";
}

function protocolLabel(protocol?: Connection["protocol"]): string {
  return protocol === "ANTHROPIC_COMPATIBLE" ? "Anthropic 兼容" : "OpenAI 兼容";
}

function capabilityLabel(capability?: Route["requiredCapability"]): string {
  const labels: Record<NonNullable<Route["requiredCapability"]>, string> = {
    TEXT_GENERATION: "文本生成",
    IMAGE_UNDERSTANDING: "图片理解",
    IMAGE_GENERATION: "图片生成",
    VIDEO_GENERATION: "视频生成",
    TOOL_CALLING: "工具调用",
  };
  return capability ? labels[capability] : "通用能力";
}
