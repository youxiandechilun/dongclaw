import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, dateOnly, dateTime, ensureAction, optional, optionalNumber, numberValue, required, requireRow } from "../core/shared";
import { credentialOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type PackageUpdate = S["com.dongclaw.backend.module.payment.model.request.RechargePackageUpdateRequest"];
type PaymentUpdate = S["com.dongclaw.backend.module.payment.model.request.PaymentConfigurationUpdateRequest"];

const editPackage: ResourceAction = {
  key: "edit-package",
  label: "编辑套餐草稿",
  description: "读取最新草稿和乐观锁版本后修改，不允许覆盖已发布套餐。",
  recovery: "版本冲突时保留输入并刷新最新数据；已发布版本通过新版本调整。",
  tone: "primary",
  fields: [
    { key: "title", label: "套餐名称", placeholder: "客户端展示名称", required: true },
    { key: "priceFen", label: "价格（分）", placeholder: "例如 1000", type: "number", required: true },
    { key: "basePoints", label: "基础积分", placeholder: "例如 1000", type: "number", required: true },
    { key: "bonusPoints", label: "赠送积分", placeholder: "没有赠送时填写 0", type: "number", required: true },
    { key: "recommended", label: "推荐套餐", placeholder: "", type: "switch" },
    { key: "purchaseLimitPerUser", label: "每用户限购", placeholder: "可选", type: "number" },
    { key: "effectiveAt", label: "生效日期", placeholder: "选择日期", type: "date" },
    { key: "expiresAt", label: "失效日期", placeholder: "选择日期", type: "date" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT",
  async initialValues(row) {
    const packageId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/recharge-packages/{packageId}", { params: { path: { packageId } } }), "充值套餐详情加载失败。");
    return new Map([
      ["title", item.title ?? ""],
      ["priceFen", item.priceFen ?? ""],
      ["basePoints", item.basePoints ?? ""],
      ["bonusPoints", item.bonusPoints ?? ""],
      ["recommended", String(item.recommended ?? false)],
      ["purchaseLimitPerUser", String(item.purchaseLimitPerUser ?? "")],
      ["effectiveAt", dateOnly(item.effectiveAt)],
      ["expiresAt", dateOnly(item.expiresAt)],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const packageId = requireRow(row).id;
    const body = {
      title: required(values, "title", "套餐名称"),
      priceFen: numberValue(values, "priceFen", "价格"),
      basePoints: numberValue(values, "basePoints", "基础积分"),
      bonusPoints: numberValue(values, "bonusPoints", "赠送积分"),
      recommended: booleanValue(values, "recommended"),
      purchaseLimitPerUser: optionalNumber(values, "purchaseLimitPerUser"),
      effectiveAt: dateTime(values, "effectiveAt"),
      expiresAt: dateTime(values, "expiresAt"),
      version: required(values, "version", "资源版本"),
    } satisfies PackageUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/recharge-packages/{packageId}", { params: { path: { packageId } }, body }), "充值套餐草稿更新失败。");
  },
};

const editPayment: ResourceAction = {
  key: "edit-payment",
  label: "编辑支付配置草稿",
  description: "读取最新非敏感字段和凭据引用后修改支付配置草稿；不回读私钥明文。",
  recovery: "版本冲突不会覆盖新数据；生效配置请先恢复为新草稿。",
  tone: "primary",
  fields: [
    {
      key: "environment",
      label: "环境",
      placeholder: "选择环境",
      type: "select",
      required: true,
      options: [
        { label: "生产", value: "PRODUCTION" },
        { label: "沙箱", value: "SANDBOX" },
      ],
    },
    { key: "appId", label: "平台应用标识", placeholder: "渠道分配的应用标识", required: true },
    { key: "merchantId", label: "商户号", placeholder: "可选" },
    { key: "merchantSerialNumber", label: "商户证书序列号", placeholder: "可选" },
    { key: "privateKeyCredentialId", label: "支付私钥", placeholder: "选择已安全保存的支付私钥", type: "select", required: true, loadOptions: () => credentialOptions(["PAYMENT_PRIVATE_KEY"]) },
    { key: "apiSecretCredentialId", label: "支付接口密钥", placeholder: "选择已安全保存的接口密钥（可选）", type: "select", loadOptions: () => credentialOptions(["PAYMENT_API_SECRET"]) },
    { key: "providerPublicKey", label: "供应商公钥", placeholder: "重新填写真实公钥", type: "textarea", required: true },
    { key: "notifyUri", label: "通知地址", placeholder: "真实 HTTPS 通知地址", required: true },
    { key: "createOrderEnabled", label: "允许创建订单", placeholder: "", type: "switch" },
    { key: "refundEnabled", label: "允许退款", placeholder: "", type: "switch" },
    { key: "certificateExpiresAt", label: "证书到期日期", placeholder: "选择日期", type: "date" },
    { key: "version", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const configurationId = requireRow(row).id;
    const item = ensureAction(await api.GET("/api/admin/v1/payment-channel-configurations/{configurationId}", { params: { path: { configurationId } } }), "支付配置详情加载失败。");
    return new Map([
      ["environment", item.environment ?? ""],
      ["appId", item.appId ?? ""],
      ["merchantId", item.merchantId ?? ""],
      ["merchantSerialNumber", item.merchantSerialNumber ?? ""],
      ["privateKeyCredentialId", item.privateKeyCredentialId ?? ""],
      ["apiSecretCredentialId", item.apiSecretCredentialId ?? ""],
      ["providerPublicKey", ""],
      ["notifyUri", item.notifyUri ?? ""],
      ["createOrderEnabled", String(item.createOrderEnabled ?? false)],
      ["refundEnabled", String(item.refundEnabled ?? false)],
      ["certificateExpiresAt", dateOnly(item.certificateExpiresAt)],
      ["version", item.version ?? ""],
    ]);
  },
  async execute(values, row) {
    const configurationId = requireRow(row).id;
    const environment = required(values, "environment", "环境");
    if (environment !== "PRODUCTION" && environment !== "SANDBOX") throw new Error("支付环境无效。");
    const body = {
      environment,
      appId: required(values, "appId", "平台应用标识"),
      merchantId: optional(values, "merchantId"),
      merchantSerialNumber: optional(values, "merchantSerialNumber"),
      privateKeyCredentialId: required(values, "privateKeyCredentialId", "支付私钥"),
      apiSecretCredentialId: optional(values, "apiSecretCredentialId"),
      providerPublicKey: required(values, "providerPublicKey", "供应商公钥"),
      notifyUri: required(values, "notifyUri", "通知地址"),
      createOrderEnabled: booleanValue(values, "createOrderEnabled"),
      refundEnabled: booleanValue(values, "refundEnabled"),
      certificateExpiresAt: dateTime(values, "certificateExpiresAt"),
      version: required(values, "version", "资源版本"),
    } satisfies PaymentUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/payment-channel-configurations/{configurationId}", { params: { path: { configurationId } }, body }), "支付配置草稿更新失败。");
  },
};

export const billingEditActionMap: PageActionMap = {
  packages: { packages: { rowActions: [editPackage] } },
  payments: { configurations: { rowActions: [editPayment] } },
};
