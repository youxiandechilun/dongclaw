import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, ensureAction, numberValue, optional, required, requireRow } from "../core/shared";
import { credentialOptions, legalAgreementOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type AuthUpdate = S["com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationUpdateRequest"];
type Agreement = S["com.dongclaw.backend.module.userauth.model.request.RequiredAgreementRequest"];

function agreementLines(values: ReadonlyMap<string, string>): Agreement[] {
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

const editAuth: ResourceAction = {
  key: "edit-auth",
  label: "编辑登录配置草稿",
  description: "读取最新登录配置和乐观锁版本后修改；微信 AppSecret 只保留安全凭据引用。",
  recovery: "版本冲突不会覆盖新配置；活动配置需恢复为新草稿。",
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
    { key: "wechatAppId", label: "微信应用标识", placeholder: "微信开放平台分配的应用标识" },
    { key: "wechatCredentialId", label: "微信应用凭据", placeholder: "选择已安全保存的微信凭据", type: "select", loadOptions: () => credentialOptions(["WECHAT_APP_SECRET"]) },
    { key: "wechatCallbackUri", label: "微信回调地址", placeholder: "真实 HTTPS 地址" },
    { key: "accessTokenSeconds", label: "访问令牌秒数", placeholder: "例如 1800", type: "number", required: true },
    { key: "refreshTokenSeconds", label: "刷新令牌秒数", placeholder: "例如 2592000", type: "number", required: true },
    { key: "maxActiveSessions", label: "最大活动会话数", placeholder: "例如 5", type: "number", required: true },
    { key: "inactiveSessionSeconds", label: "不活跃会话秒数", placeholder: "例如 604800", type: "number", required: true },
    { key: "requiredAgreements", label: "必需协议", placeholder: "选择已发布协议", type: "select", multiple: true, required: true, loadOptions: legalAgreementOptions },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const configurationId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/user-auth/configurations/{configurationId}", { params: { path: { configurationId } } }), "登录配置详情加载失败。");
    return new Map([
      ["registrationEnabled", String(item.registrationEnabled ?? false)],
      ["loginEnabled", String(item.loginEnabled ?? false)],
      ["smsEnabled", String(item.smsEnabled ?? false)],
      ["wechatEnabled", String(item.wechatEnabled ?? false)],
      ["defaultMethod", item.defaultMethod ?? ""],
      ["allowMethodSwitch", String(item.allowMethodSwitch ?? false)],
      ["autoRegisterPhone", String(item.autoRegisterPhone ?? false)],
      ["autoRegisterWechat", String(item.autoRegisterWechat ?? false)],
      ["wechatAppId", item.wechatAppId ?? ""],
      ["wechatCredentialId", item.wechatCredentialId ?? ""],
      ["wechatCallbackUri", item.wechatCallbackUri ?? ""],
      ["accessTokenSeconds", String(item.accessTokenSeconds ?? "")],
      ["refreshTokenSeconds", String(item.refreshTokenSeconds ?? "")],
      ["maxActiveSessions", String(item.maxActiveSessions ?? "")],
      ["inactiveSessionSeconds", String(item.inactiveSessionSeconds ?? "")],
      ["requiredAgreements", (item.requiredAgreements ?? []).map((agreement) => `${agreement.documentKey}=${agreement.documentVersion}`).join("\n")],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const configurationId = requireRow(row).id;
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
      wechatAppId: optional(values, "wechatAppId"),
      wechatCredentialId: optional(values, "wechatCredentialId"),
      wechatCallbackUri: optional(values, "wechatCallbackUri"),
      accessTokenSeconds: numberValue(values, "accessTokenSeconds", "访问令牌秒数"),
      refreshTokenSeconds: numberValue(values, "refreshTokenSeconds", "刷新令牌秒数"),
      maxActiveSessions: numberValue(values, "maxActiveSessions", "最大活动会话数"),
      inactiveSessionSeconds: numberValue(values, "inactiveSessionSeconds", "不活跃会话秒数"),
      requiredAgreements: agreementLines(values),
      version: required(values, "version", "资源版本"),
    } satisfies AuthUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/user-auth/configurations/{configurationId}", { params: { path: { configurationId } }, body }), "登录配置草稿更新失败。");
  },
};

export const authEditActionMap: PageActionMap = {
  "account-login": { configurations: { rowActions: [editAuth] } },
};
