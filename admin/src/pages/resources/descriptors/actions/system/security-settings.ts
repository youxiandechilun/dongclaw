import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, csv, dateTime, ensureAction, generatedTechnicalKey, optionalNumber, required, requireRow } from "../core/shared";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type PolicyCreate = S["com.dongclaw.backend.module.security.model.request.SecurityPolicyCreateRequest"];
type CredentialCreate = S["com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest"];
type CredentialRotate = S["com.dongclaw.backend.module.security.model.request.SecurityCredentialRotateRequest"];
type UpdateSettings = S["com.dongclaw.backend.module.system.model.SystemMetadataModels.UpdateSettings"];

const createPolicy: ResourceAction = {
  key: "create-policy",
  label: "创建安全策略草稿",
  description: "创建登录、验证码、支付、退款或留存安全策略的版本化草稿。",
  recovery: "草稿不参与风险判定；发布后需要调整时创建新版本。",
  tone: "primary",
  fields: [
    {
      key: "type",
      label: "策略类型",
      placeholder: "选择类型",
      type: "select",
      required: true,
      options: [
        { label: "管理员 IP 访问", value: "ADMIN_IP_ACCESS" },
        { label: "管理员认证", value: "ADMIN_AUTHENTICATION" },
        { label: "增强认证", value: "STEP_UP_AUTHENTICATION" },
        { label: "用户登录限流", value: "USER_LOGIN_RATE_LIMIT" },
        { label: "验证码限流", value: "VERIFICATION_RATE_LIMIT" },
        { label: "支付风险", value: "PAYMENT_RISK" },
        { label: "退款风险", value: "REFUND_RISK" },
        { label: "临时限制", value: "TEMPORARY_RESTRICTION" },
        { label: "事件留存", value: "EVENT_RETENTION" },
      ],
    },
    {
      key: "riskLevel",
      label: "风险等级",
      placeholder: "选择等级",
      type: "select",
      required: true,
      options: [
        { label: "低", value: "LOW" },
        { label: "中", value: "MEDIUM" },
        { label: "高", value: "HIGH" },
        { label: "严重", value: "CRITICAL" },
      ],
    },
    { key: "subject", label: "策略对象", placeholder: "明确策略作用对象", required: true },
    { key: "windowSeconds", label: "统计窗口秒数", placeholder: "可选", type: "number" },
    { key: "maxAttempts", label: "最大尝试次数", placeholder: "可选", type: "number" },
    { key: "lockSeconds", label: "锁定秒数", placeholder: "可选", type: "number" },
    { key: "amountThresholdFen", label: "金额阈值（分）", placeholder: "可选", type: "number" },
    { key: "requireMfa", label: "要求增强认证", placeholder: "", type: "switch" },
    { key: "retentionDays", label: "留存天数", placeholder: "可选", type: "number" },
    { key: "ipCidrs", label: "IP 网段", placeholder: "逗号或换行分隔", type: "textarea" },
  ],
  initialValues: async () => new Map([["policyKey", generatedTechnicalKey("SECURITY_POLICY")]]),
  async execute(values) {
    const type = required(values, "type", "策略类型");
    const riskLevel = required(values, "riskLevel", "风险等级");
    const allowedTypes = [
      "ADMIN_IP_ACCESS",
      "ADMIN_AUTHENTICATION",
      "STEP_UP_AUTHENTICATION",
      "USER_LOGIN_RATE_LIMIT",
      "VERIFICATION_RATE_LIMIT",
      "PAYMENT_RISK",
      "REFUND_RISK",
      "TEMPORARY_RESTRICTION",
      "EVENT_RETENTION",
    ] as const;
    const allowedLevels = ["LOW", "MEDIUM", "HIGH", "CRITICAL"] as const;
    if (!allowedTypes.includes(type as (typeof allowedTypes)[number])) throw new Error("策略类型无效。");
    if (!allowedLevels.includes(riskLevel as (typeof allowedLevels)[number])) throw new Error("风险等级无效。");
    const body = {
      policyKey: required(values, "policyKey", "内部策略标识"),
      type: type as PolicyCreate["type"],
      riskLevel: riskLevel as PolicyCreate["riskLevel"],
      subject: required(values, "subject", "策略对象"),
      windowSeconds: optionalNumber(values, "windowSeconds"),
      maxAttempts: optionalNumber(values, "maxAttempts"),
      lockSeconds: optionalNumber(values, "lockSeconds"),
      amountThresholdFen: optionalNumber(values, "amountThresholdFen"),
      requireMfa: booleanValue(values, "requireMfa"),
      retentionDays: optionalNumber(values, "retentionDays"),
      ipCidrs: csv(values, "ipCidrs"),
    } satisfies PolicyCreate;
    ensureAction(await api.POST("/api/admin/v1/security/policies", { body }), "安全策略草稿创建失败。");
  },
};

const publishPolicy: ResourceAction = {
  key: "publish-policy",
  label: "发布安全策略",
  description: "发布后策略将参与真实登录、验证码、支付或退款风险判定。",
  recovery: "历史版本保留；需要调整时创建新草稿并重新发布。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status === "DRAFT",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const policyId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/security/policies/{policyId}/publish", { params: { path: { policyId } } }), "安全策略发布失败。");
  },
};

const credentialPurposeOptions = [
  { label: "消息供应商密钥", value: "MESSAGE_PROVIDER_SECRET" },
  { label: "SMTP 密码", value: "SMTP_PASSWORD" },
  { label: "微信 AppSecret", value: "WECHAT_APP_SECRET" },
  { label: "支付私钥", value: "PAYMENT_PRIVATE_KEY" },
  { label: "支付 API 密钥", value: "PAYMENT_API_SECRET" },
  { label: "电子发票密钥", value: "ELECTRONIC_INVOICE_PROVIDER_SECRET" },
  { label: "AI 服务接口密钥", value: "AI_SERVICE_API_KEY" },
  { label: "聊天渠道密钥", value: "CHAT_CHANNEL_SECRET" },
] as const;

const createCredential: ResourceAction = {
  key: "create-credential",
  label: "提交安全凭据",
  description: "把新的敏感值加密保存为不可回读凭据；页面后续只显示用途和脱敏摘要。",
  recovery: "凭据不能回读；需要替换时创建轮换记录，旧凭据状态和审计记录保留。",
  tone: "primary",
  fields: [
    { key: "purpose", label: "凭据用途", placeholder: "选择用途", type: "select", required: true, options: credentialPurposeOptions },
    { key: "value", label: "敏感值", placeholder: "提交后不会再次显示明文", type: "password", required: true, help: "接口失败时会保留本次输入供修正；成功后立即从表单状态清除。" },
    { key: "expiresAt", label: "到期日期", placeholder: "可选", type: "date" },
  ],
  async execute(values) {
    const purpose = required(values, "purpose", "凭据用途");
    if (!credentialPurposeOptions.some((option) => option.value === purpose)) throw new Error("凭据用途无效。");
    const body = {
      purpose: purpose as CredentialCreate["purpose"],
      value: required(values, "value", "敏感值"),
      expiresAt: dateTime(values, "expiresAt"),
    } satisfies CredentialCreate;
    ensureAction(await api.POST("/api/admin/v1/security/credentials", { body }), "安全凭据提交失败。");
  },
};

const rotateCredential: ResourceAction = {
  key: "rotate-credential",
  label: "轮换凭据",
  description: "提交新的敏感值并把当前凭据标记为已轮换，明文不会回读。",
  recovery: "旧凭据元数据和轮换原因保留；依赖配置需要按业务流程引用新凭据。",
  tone: "danger",
  fields: [
    { key: "value", label: "新敏感值", placeholder: "提交后不会再次显示明文", type: "password", required: true },
    { key: "reason", label: "轮换原因", placeholder: "到期、泄露处置或计划轮换依据", type: "textarea", required: true },
    { key: "expiresAt", label: "新凭据到期日期", placeholder: "可选", type: "date" },
  ],
  visible: (row) => row.status === "ACTIVE",
  confirmationText: (row) => row?.id,
  async execute(values, row) {
    const credentialId = requireRow(row).id;
    const body = {
      value: required(values, "value", "新敏感值"),
      reason: required(values, "reason", "轮换原因"),
      expiresAt: dateTime(values, "expiresAt"),
    } satisfies CredentialRotate;
    ensureAction(await api.POST("/api/admin/v1/security/credentials/{credentialId}/rotations", { params: { path: { credentialId } }, body }), "安全凭据轮换失败。");
  },
};

const updateSetting: ResourceAction = {
  key: "update-setting",
  label: "修改设置",
  description: "按当前版本更新一个低风险系统设置，版本冲突时不会覆盖其他管理员的新值。",
  recovery: "操作记录保留；如需恢复请再次提交明确的新值。",
  tone: "warning",
  fields: [
    { key: "value", label: "设置值", placeholder: "新的明确值", required: true },
    { key: "description", label: "说明", placeholder: "设置用途说明", type: "textarea", required: true },
    { key: "version", label: "当前版本", placeholder: "自动读取", required: true },
  ],
  initialValues: async (row) => {
    const item = requireRow(row);
    return new Map([
      ["group", item.cells[0] ?? ""],
      ["key", item.cells[1] ?? ""],
      ["value", item.cells[2] ?? ""],
      ["description", item.cells[3] ?? ""],
      ["version", item.cells[5] ?? ""],
    ]);
  },
  async execute(values) {
    const body = {
      settings: [
        {
          group: required(values, "group", "分组"),
          key: required(values, "key", "内部设置标识"),
          value: required(values, "value", "设置值"),
          description: required(values, "description", "说明"),
          version: required(values, "version", "当前版本"),
        },
      ],
    } satisfies UpdateSettings;
    ensureAction(await api.PATCH("/api/admin/v1/system/settings", { body }), "系统设置更新失败。");
  },
};

export const securitySettingsActionMap: PageActionMap = {
  security: {
    policies: { actions: [createPolicy], rowActions: [publishPolicy] },
    credentials: { actions: [createCredential], rowActions: [rotateCredential] },
  },
  settings: { settings: { rowActions: [updateSetting] } },
};
