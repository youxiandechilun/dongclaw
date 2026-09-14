import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type SecurityPolicy = S["com.dongclaw.backend.module.security.model.response.SecurityPolicyResponse"];
type SecurityCredential = S["com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse"];
type RiskEvent = S["com.dongclaw.backend.module.security.model.response.SecurityRiskEventResponse"];
type LoginEvent = S["com.dongclaw.backend.module.security.model.response.SecurityLoginEventResponse"];

export const securityDefinitions: readonly ResourceDefinition[] = [
  {
    key: "security",
    title: "安全与风控",
    description: "查看登录与风险事件，维护安全策略和外部渠道安全凭据引用。",
    notice: "安全凭据只显示用途、脱敏摘要、算法和密钥版本，不回读密钥明文。",
    primaryAction: "创建安全策略草稿",
    views: [
      {
        key: "policies",
        label: "安全策略",
        columns: ["记录编号", "策略键", "类型", "风险级别", "策略版本", "窗口秒数", "最大尝试", "锁定秒数", "金额阈值", "需要 MFA", "保留天数", "最近校验"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/security/policies", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<SecurityPolicy>(r, "安全策略加载失败。", (i) => ({
            id: fallback(i.recordId),
            cells: [
              fallback(i.recordId),
              fallback(i.policyKey),
              fallback(i.type),
              fallback(i.riskLevel),
              fallback(i.policyVersion),
              formatInteger(i.windowSeconds),
              formatInteger(i.maxAttempts),
              formatInteger(i.lockSeconds),
              formatFen(i.amountThresholdFen),
              i.requireMfa ? "是" : "否",
              formatInteger(i.retentionDays),
              formatDateTime(i.lastValidatedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            actionData: new Map([
              ["riskLevel", String(i.riskLevel ?? "")],
              ["subject", String(i.subject ?? "")],
              ["windowSeconds", String(i.windowSeconds ?? "")],
              ["maxAttempts", String(i.maxAttempts ?? "")],
              ["lockSeconds", String(i.lockSeconds ?? "")],
              ["amountThresholdFen", String(i.amountThresholdFen ?? "")],
              ["requireMfa", String(i.requireMfa ?? false)],
              ["retentionDays", String(i.retentionDays ?? "")],
              ["ipCidrs", (i.ipCidrs ?? []).join("\n")],
              ["version", String(i.version ?? "")],
            ]),
          }));
        },
      },
      {
        key: "credentials",
        label: "安全凭据",
        columns: ["凭据编号", "用途", "脱敏摘要", "加密算法", "密钥版本", "过期时间", "最近校验", "版本", "更新时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/security/credentials", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<SecurityCredential>(r, "安全凭据加载失败。", (i) => ({
            id: fallback(i.credentialId),
            cells: [
              fallback(i.credentialId),
              fallback(i.purpose),
              fallback(i.maskedSummary),
              fallback(i.cipherAlgorithm),
              fallback(i.keyVersion),
              formatDateTime(i.expiresAt),
              formatDateTime(i.lastValidatedAt),
              fallback(i.version),
              formatDateTime(i.updatedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "risk-events",
        label: "风险事件",
        columns: ["记录编号", "类型", "风险级别", "主体类型", "主体", "业务码", "来源编号", "发生时间", "解决时间", "版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/security/risk-events", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "occurredAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<RiskEvent>(r, "风险事件加载失败。", (i) => ({
            id: fallback(i.recordId),
            cells: [
              fallback(i.recordId),
              fallback(i.type),
              fallback(i.riskLevel),
              fallback(i.subjectType),
              fallback(i.subject),
              fallback(i.businessCode),
              fallback(i.sourceId),
              formatDateTime(i.occurredAt),
              formatDateTime(i.resolvedAt),
              fallback(i.version),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "login-events",
        label: "登录事件",
        columns: ["记录编号", "主体类型", "主体编号", "认证方式", "业务码", "脱敏 IP", "请求编号", "发生时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/security/login-events", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "occurredAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<LoginEvent>(r, "登录事件加载失败。", (i) => ({
            id: fallback(i.recordId),
            cells: [
              fallback(i.recordId),
              fallback(i.principalType),
              fallback(i.principalId),
              fallback(i.authenticationMethod),
              fallback(i.businessCode),
              fallback(i.ipAddressMasked),
              fallback(i.requestId),
              formatDateTime(i.occurredAt),
            ],
            status: fallback(i.outcome),
            statusTone: toneOf(i.outcome),
          }));
        },
      },
    ],
  },
];
