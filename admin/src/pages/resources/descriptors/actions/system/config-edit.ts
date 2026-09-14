import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, csv, ensureAction, numberValue, optionalNumber, required, requireRow } from "../core/shared";
import { credentialOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type MessageUpdate = S["com.dongclaw.backend.module.message.model.request.MessageConfigurationUpdateRequest"];
type PolicyUpdate = S["com.dongclaw.backend.module.security.model.request.SecurityPolicyUpdateRequest"];

const editMessage: ResourceAction = {
  key: "edit-message",
  label: "编辑消息配置草稿",
  description: "读取最新短信配置和凭据引用后修改；测试手机号因脱敏需重新填写。",
  recovery: "版本冲突不会覆盖新配置；活动配置通过新草稿调整。",
  tone: "primary",
  fields: [
    { key: "accessKeyId", label: "供应商访问账号", placeholder: "短信供应商分配的访问标识", required: true },
    { key: "credentialId", label: "供应商访问凭据", placeholder: "选择已安全保存的消息服务凭据", type: "select", required: true, loadOptions: () => credentialOptions(["MESSAGE_PROVIDER_SECRET"]) },
    { key: "smsSignature", label: "短信签名", placeholder: "已审核签名", required: true },
    { key: "loginTemplateCode", label: "登录模板", placeholder: "真实模板编码", required: true },
    { key: "bindPhoneTemplateCode", label: "绑定手机模板", placeholder: "真实模板编码", required: true },
    { key: "securityAlertTemplateCode", label: "安全提醒模板", placeholder: "真实模板编码", required: true },
    { key: "testPhoneNumber", label: "登记测试手机号", placeholder: "需重新填写完整测试号码", required: true },
    { key: "unitCostMicrosYuan", label: "单条成本（微元）", placeholder: "例如 45000", type: "number", required: true },
    { key: "codeLength", label: "验证码长度", placeholder: "例如 6", type: "number", required: true },
    { key: "expiresSeconds", label: "有效秒数", placeholder: "例如 300", type: "number", required: true },
    { key: "resendAfterSeconds", label: "重发间隔秒数", placeholder: "例如 60", type: "number", required: true },
    { key: "phoneHourlyLimit", label: "单手机每小时上限", placeholder: "例如 5", type: "number", required: true },
    { key: "phoneDailyLimit", label: "单手机每日上限", placeholder: "例如 10", type: "number", required: true },
    { key: "ipHourlyLimit", label: "单 IP 每小时上限", placeholder: "例如 20", type: "number", required: true },
    { key: "ipDailyLimit", label: "单 IP 每日上限", placeholder: "例如 100", type: "number", required: true },
    { key: "maxFailures", label: "最大失败次数", placeholder: "例如 5", type: "number", required: true },
    { key: "lockSeconds", label: "锁定秒数", placeholder: "例如 900", type: "number", required: true },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const configurationId = requireRow(row).id;
    const item = ensureAction(
      await api.GET("/api/admin/v1/message-provider-configurations/{configurationId}", { params: { path: { configurationId } } }),
      "消息配置详情加载失败。",
    );
    const policy = item.verificationPolicy;
    return new Map([
      ["accessKeyId", item.accessKeyId ?? ""],
      ["credentialId", item.credentialId ?? ""],
      ["smsSignature", item.smsSignature ?? ""],
      ["loginTemplateCode", item.loginTemplateCode ?? ""],
      ["bindPhoneTemplateCode", item.bindPhoneTemplateCode ?? ""],
      ["securityAlertTemplateCode", item.securityAlertTemplateCode ?? ""],
      ["testPhoneNumber", ""],
      ["unitCostMicrosYuan", item.unitCostMicrosYuan ?? ""],
      ["codeLength", String(policy?.codeLength ?? "")],
      ["expiresSeconds", String(policy?.expiresSeconds ?? "")],
      ["resendAfterSeconds", String(policy?.resendAfterSeconds ?? "")],
      ["phoneHourlyLimit", String(policy?.phoneHourlyLimit ?? "")],
      ["phoneDailyLimit", String(policy?.phoneDailyLimit ?? "")],
      ["ipHourlyLimit", String(policy?.ipHourlyLimit ?? "")],
      ["ipDailyLimit", String(policy?.ipDailyLimit ?? "")],
      ["maxFailures", String(policy?.maxFailures ?? "")],
      ["lockSeconds", String(policy?.lockSeconds ?? "")],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const configurationId = requireRow(row).id;
    const body = {
      accessKeyId: required(values, "accessKeyId", "供应商访问账号"),
      credentialId: required(values, "credentialId", "供应商访问凭据"),
      smsSignature: required(values, "smsSignature", "短信签名"),
      loginTemplateCode: required(values, "loginTemplateCode", "登录模板"),
      bindPhoneTemplateCode: required(values, "bindPhoneTemplateCode", "绑定手机模板"),
      securityAlertTemplateCode: required(values, "securityAlertTemplateCode", "安全提醒模板"),
      testPhoneNumber: required(values, "testPhoneNumber", "登记测试手机号"),
      unitCostMicrosYuan: numberValue(values, "unitCostMicrosYuan", "单条成本"),
      verificationPolicy: {
        codeLength: numberValue(values, "codeLength", "验证码长度"),
        expiresSeconds: numberValue(values, "expiresSeconds", "有效秒数"),
        resendAfterSeconds: numberValue(values, "resendAfterSeconds", "重发间隔秒数"),
        phoneHourlyLimit: numberValue(values, "phoneHourlyLimit", "单手机每小时上限"),
        phoneDailyLimit: numberValue(values, "phoneDailyLimit", "单手机每日上限"),
        ipHourlyLimit: numberValue(values, "ipHourlyLimit", "单 IP 每小时上限"),
        ipDailyLimit: numberValue(values, "ipDailyLimit", "单 IP 每日上限"),
        maxFailures: numberValue(values, "maxFailures", "最大失败次数"),
        lockSeconds: numberValue(values, "lockSeconds", "锁定秒数"),
      },
      version: required(values, "version", "资源版本"),
    } satisfies MessageUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/message-provider-configurations/{configurationId}", { params: { path: { configurationId } }, body }), "消息配置草稿更新失败。");
  },
};

const editPolicy: ResourceAction = {
  key: "edit-policy",
  label: "编辑安全策略草稿",
  description: "读取最新安全策略与乐观锁版本后修改阈值和作用范围。",
  recovery: "版本冲突不会覆盖新策略；已发布策略通过新版本调整。",
  tone: "primary",
  fields: [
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
    { key: "subject", label: "策略对象", placeholder: "明确作用对象", required: true },
    { key: "windowSeconds", label: "统计窗口秒数", placeholder: "可选", type: "number" },
    { key: "maxAttempts", label: "最大尝试次数", placeholder: "可选", type: "number" },
    { key: "lockSeconds", label: "锁定秒数", placeholder: "可选", type: "number" },
    { key: "amountThresholdFen", label: "金额阈值（分）", placeholder: "可选", type: "number" },
    { key: "requireMfa", label: "要求增强认证", placeholder: "", type: "switch" },
    { key: "retentionDays", label: "留存天数", placeholder: "可选", type: "number" },
    { key: "ipCidrs", label: "IP 网段", placeholder: "逗号或换行分隔", type: "textarea" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT",
  async initialValues(row) {
    const item = requireRow(row);
    if (!item.actionData) throw new Error("安全策略缺少编辑所需的原始版本数据，请刷新列表后重试。");
    return new Map(item.actionData);
  },
  async execute(values, row) {
    const policyId = requireRow(row).id;
    const body = {
      riskLevel: required(values, "riskLevel", "风险等级") as PolicyUpdate["riskLevel"],
      subject: required(values, "subject", "策略对象"),
      windowSeconds: optionalNumber(values, "windowSeconds"),
      maxAttempts: optionalNumber(values, "maxAttempts"),
      lockSeconds: optionalNumber(values, "lockSeconds"),
      amountThresholdFen: optionalNumber(values, "amountThresholdFen"),
      requireMfa: booleanValue(values, "requireMfa"),
      retentionDays: optionalNumber(values, "retentionDays"),
      ipCidrs: csv(values, "ipCidrs"),
      version: required(values, "version", "资源版本"),
    } satisfies PolicyUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/security/policies/{policyId}", { params: { path: { policyId } }, body }), "安全策略草稿更新失败。");
  },
};

export const systemEditActionMap: PageActionMap = {
  messages: { configurations: { rowActions: [editMessage] } },
  security: { policies: { rowActions: [editPolicy] } },
};
