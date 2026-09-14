import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, ensureAction, numberValue, required, requireRow } from "../core/shared";
import { credentialOptions, legalAgreementOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type AuthCreate = S["com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationCreateRequest"];
type RequiredAgreement = S["com.dongclaw.backend.module.userauth.model.request.RequiredAgreementRequest"];
type MessageCreate = S["com.dongclaw.backend.module.message.model.request.MessageConfigurationCreateRequest"];
type MessageTest = S["com.dongclaw.backend.module.message.model.request.MessageTestSendRequest"];

function agreements(values: ReadonlyMap<string, string>): RequiredAgreement[] {
  return (values.get("requiredAgreements") ?? "")
    .split(/\n/)
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line) => {
      const [documentKey, documentVersion, ...rest] = line.split("=").map((part) => part.trim());
      if (!documentKey || !documentVersion || rest.length) throw new Error("必需协议必须每行使用“文档键=版本”格式。");
      return { documentKey, documentVersion };
    });
}

const createAuth: ResourceAction = {
  key: "create-auth",
  label: "创建登录配置草稿",
  description: "创建注册、短信验证码、微信扫码和会话时长的版本化配置。",
  recovery: "草稿不影响当前登录；可以真实校验后发布，历史版本可恢复为新草稿。",
  tone: "primary",
  fields: [
    { key: "registrationEnabled", label: "允许注册", placeholder: "", type: "switch" },
    { key: "loginEnabled", label: "允许登录", placeholder: "", type: "switch" },
    { key: "smsEnabled", label: "启用短信验证码", placeholder: "", type: "switch" },
    { key: "wechatEnabled", label: "启用微信扫码", placeholder: "", type: "switch" },
    {
      key: "defaultMethod",
      label: "默认登录方式",
      placeholder: "选择方式",
      type: "select",
      required: true,
      options: [
        { label: "手机验证码", value: "PHONE_CODE" },
        { label: "微信扫码", value: "WECHAT_QR" },
      ],
    },
    { key: "allowMethodSwitch", label: "允许切换方式", placeholder: "", type: "switch" },
    { key: "autoRegisterPhone", label: "手机首次登录自动注册", placeholder: "", type: "switch" },
    { key: "autoRegisterWechat", label: "微信首次登录自动注册", placeholder: "", type: "switch" },
    { key: "wechatAppId", label: "微信应用标识", placeholder: "启用微信时填写" },
    { key: "wechatCredentialId", label: "微信应用凭据", placeholder: "选择已安全保存的微信凭据", type: "select", loadOptions: () => credentialOptions(["WECHAT_APP_SECRET"]) },
    { key: "wechatCallbackUri", label: "微信回调地址", placeholder: "真实 HTTPS 回调地址" },
    { key: "accessTokenSeconds", label: "访问令牌秒数", placeholder: "例如 1800", type: "number", required: true },
    { key: "refreshTokenSeconds", label: "刷新令牌秒数", placeholder: "例如 2592000", type: "number", required: true },
    { key: "maxActiveSessions", label: "最大活动会话数", placeholder: "例如 5", type: "number", required: true },
    { key: "inactiveSessionSeconds", label: "不活跃会话秒数", placeholder: "例如 604800", type: "number", required: true },
    { key: "requiredAgreements", label: "必需协议", placeholder: "选择已发布协议", type: "select", multiple: true, required: true, loadOptions: legalAgreementOptions },
  ],
  async execute(values) {
    const defaultMethod = required(values, "defaultMethod", "默认登录方式");
    if (defaultMethod !== "PHONE_CODE" && defaultMethod !== "WECHAT_QR") throw new Error("默认登录方式无效。");
    const body = {
      registrationEnabled: booleanValue(values, "registrationEnabled"),
      loginEnabled: booleanValue(values, "loginEnabled"),
      smsEnabled: booleanValue(values, "smsEnabled"),
      wechatEnabled: booleanValue(values, "wechatEnabled"),
      defaultMethod,
      allowMethodSwitch: booleanValue(values, "allowMethodSwitch"),
      autoRegisterPhone: booleanValue(values, "autoRegisterPhone"),
      autoRegisterWechat: booleanValue(values, "autoRegisterWechat"),
      wechatAppId: values.get("wechatAppId")?.trim() || undefined,
      wechatCredentialId: values.get("wechatCredentialId")?.trim() || undefined,
      wechatCallbackUri: values.get("wechatCallbackUri")?.trim() || undefined,
      accessTokenSeconds: numberValue(values, "accessTokenSeconds", "访问令牌秒数"),
      refreshTokenSeconds: numberValue(values, "refreshTokenSeconds", "刷新令牌秒数"),
      maxActiveSessions: numberValue(values, "maxActiveSessions", "最大活动会话数"),
      inactiveSessionSeconds: numberValue(values, "inactiveSessionSeconds", "不活跃会话秒数"),
      requiredAgreements: agreements(values),
    } satisfies AuthCreate;
    ensureAction(await api.POST("/api/admin/v1/user-auth/configurations", { body }), "登录配置草稿创建失败。");
  },
};

function authLifecycle(endpoint: "validate" | "publish" | "restore-as-draft", label: string, statuses: readonly string[], tone: ResourceAction["tone"]): ResourceAction {
  return {
    key: `auth-${endpoint}`,
    label,
    description:
      endpoint === "validate"
        ? "真实校验登录方式、短信模板、微信回调和必需协议。"
        : endpoint === "publish"
          ? "发布后客户端登录入口按新配置展示和执行。"
          : "从历史版本创建新的可编辑草稿。",
    recovery: "历史配置保留；发布前可以修正草稿，发布后可以从历史版本创建新草稿。",
    tone,
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: tone === "danger" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const configurationId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/user-auth/configurations/{configurationId}/validate", { params: { path: { configurationId } } })
          : endpoint === "publish"
            ? await api.POST("/api/admin/v1/user-auth/configurations/{configurationId}/publish", { params: { path: { configurationId } } })
            : await api.POST("/api/admin/v1/user-auth/configurations/{configurationId}/restore-as-draft", { params: { path: { configurationId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

const createMessage: ResourceAction = {
  key: "create-message",
  label: "创建消息配置草稿",
  description: "创建阿里云短信供应商、模板与验证码风控参数的版本化配置。",
  recovery: "草稿不发送消息；发布前必须真实校验，敏感密钥只引用安全凭据。",
  tone: "primary",
  fields: [
    { key: "accessKeyId", label: "供应商访问账号", placeholder: "短信供应商分配的访问标识", required: true },
    { key: "credentialId", label: "供应商访问凭据", placeholder: "选择已安全保存的消息服务凭据", type: "select", required: true, loadOptions: () => credentialOptions(["MESSAGE_PROVIDER_SECRET"]) },
    { key: "smsSignature", label: "短信签名", placeholder: "供应商已审核签名", required: true },
    { key: "loginTemplateCode", label: "登录模板", placeholder: "真实模板编码", required: true },
    { key: "bindPhoneTemplateCode", label: "绑定手机模板", placeholder: "真实模板编码", required: true },
    { key: "securityAlertTemplateCode", label: "安全提醒模板", placeholder: "真实模板编码", required: true },
    { key: "testPhoneNumber", label: "登记测试手机号", placeholder: "真实测试号码", required: true },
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
  ],
  async execute(values) {
    const body = {
      providerCode: "ALIYUN_SMS",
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
    } satisfies MessageCreate;
    ensureAction(await api.POST("/api/admin/v1/message-provider-configurations", { body }), "消息配置草稿创建失败。");
  },
};

function messageLifecycle(endpoint: "validate" | "publish" | "disable", label: string, statuses: readonly string[], tone: ResourceAction["tone"]): ResourceAction {
  return {
    key: `message-${endpoint}`,
    label,
    description:
      endpoint === "validate"
        ? "真实校验短信供应商、签名和模板状态。"
        : endpoint === "publish"
          ? "发布后登录验证码和安全提醒可使用该配置。"
          : "停止新的短信发送，后端会检查登录方式依赖。",
    recovery: "配置历史和发送记录保留；修复后通过新草稿重新校验发布。",
    tone,
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: tone === "danger" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const configurationId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/message-provider-configurations/{configurationId}/validate", { params: { path: { configurationId } } })
          : endpoint === "publish"
            ? await api.POST("/api/admin/v1/message-provider-configurations/{configurationId}/publish", { params: { path: { configurationId } } })
            : await api.POST("/api/admin/v1/message-provider-configurations/{configurationId}/disable", { params: { path: { configurationId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

const testSend: ResourceAction = {
  key: "message-test-send",
  label: "真实测试发送",
  description: "向登记测试手机号发送真实短信，可能产生供应商费用。",
  recovery: "发送记录和供应商结果保留；失败原因会如实显示。",
  tone: "warning",
  fields: [
    { key: "phoneNumber", label: "测试手机号", placeholder: "真实测试手机号", required: true },
    {
      key: "templatePurpose",
      label: "模板用途",
      placeholder: "选择模板",
      type: "select",
      required: true,
      options: [
        { label: "登录验证码", value: "LOGIN_VERIFICATION" },
        { label: "绑定手机", value: "BIND_PHONE" },
        { label: "安全提醒", value: "SECURITY_ALERT" },
      ],
    },
  ],
  visible: (row) => row.status === "ACTIVE",
  confirmationText: (row) => row?.id,
  async execute(values, row) {
    const configurationId = requireRow(row).id;
    const templatePurpose = required(values, "templatePurpose", "模板用途");
    if (!["LOGIN_VERIFICATION", "BIND_PHONE", "SECURITY_ALERT"].includes(templatePurpose)) throw new Error("模板用途无效。");
    const body = { phoneNumber: required(values, "phoneNumber", "测试手机号"), templatePurpose: templatePurpose as MessageTest["templatePurpose"] } satisfies MessageTest;
    ensureAction(
      await api.POST("/api/admin/v1/message-provider-configurations/{configurationId}/test-sends", { params: { path: { configurationId } }, body }),
      "真实测试短信发送失败。",
    );
  },
};

export const accessMessagingActionMap: PageActionMap = {
  "account-login": {
    configurations: {
      actions: [createAuth],
      rowActions: [
        authLifecycle("validate", "真实校验", ["DRAFT", "ERROR"], "primary"),
        authLifecycle("publish", "发布登录配置", ["READY_TO_PUBLISH"], "danger"),
        authLifecycle("restore-as-draft", "恢复为新草稿", ["ACTIVE", "HISTORICAL", "ERROR"], "warning"),
      ],
    },
  },
  messages: {
    configurations: {
      actions: [createMessage],
      rowActions: [
        messageLifecycle("validate", "真实校验", ["DRAFT", "ERROR"], "primary"),
        messageLifecycle("publish", "发布消息配置", ["READY_TO_PUBLISH"], "danger"),
        testSend,
        messageLifecycle("disable", "停用消息配置", ["ACTIVE"], "danger"),
      ],
    },
  },
};
