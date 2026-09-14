import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, dateTime, ensureAction, optional, required, requireRow } from "../core/shared";
import { credentialOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type PaymentCreate = S["com.dongclaw.backend.module.payment.model.request.PaymentConfigurationCreateRequest"];
type ReconciliationCreate = S["com.dongclaw.backend.module.payment.model.request.reconciliation.CreateReconciliationRequest"];
type InvoiceIssue = S["com.dongclaw.backend.module.payment.model.request.invoice.InvoiceIssueRequest"];
type ProcessingRecord = S["com.dongclaw.backend.module.supportrequest.model.ServiceRequestRequests.ProcessingRecord"];
type ResolveRequest = S["com.dongclaw.backend.module.supportrequest.model.ServiceRequestRequests.Resolve"];

const createPaymentConfiguration: ResourceAction = {
  key: "create-payment-configuration",
  label: "创建支付配置草稿",
  description: "为微信支付或支付宝创建独立配置草稿；凭据只通过安全凭据编号引用。",
  recovery: "草稿可以继续校验或停用；不会回读私钥与 API 密钥明文。",
  tone: "primary",
  fields: [
    {
      key: "channelCode",
      label: "支付渠道",
      placeholder: "选择渠道",
      type: "select",
      required: true,
      options: [
        { label: "微信支付", value: "WECHAT_PAY" },
        { label: "支付宝", value: "ALIPAY" },
      ],
    },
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
    { key: "appId", label: "平台应用标识", placeholder: "微信或支付宝分配的应用标识", required: true },
    { key: "merchantId", label: "商户号", placeholder: "渠道商户号" },
    { key: "merchantSerialNumber", label: "商户证书序列号", placeholder: "微信支付需要时填写" },
    { key: "privateKeyCredentialId", label: "支付私钥", placeholder: "选择已安全保存的支付私钥", type: "select", required: true, loadOptions: () => credentialOptions(["PAYMENT_PRIVATE_KEY"]) },
    { key: "apiSecretCredentialId", label: "支付接口密钥", placeholder: "选择已安全保存的接口密钥（可选）", type: "select", loadOptions: () => credentialOptions(["PAYMENT_API_SECRET"]) },
    { key: "providerPublicKey", label: "供应商公钥", placeholder: "渠道公钥或平台证书内容", type: "textarea", required: true },
    { key: "notifyUri", label: "通知地址", placeholder: "后端部署后的 HTTPS 通知地址", required: true },
    { key: "createOrderEnabled", label: "允许创建订单", placeholder: "", type: "switch" },
    { key: "refundEnabled", label: "允许退款", placeholder: "", type: "switch" },
    { key: "certificateExpiresAt", label: "证书到期日期", placeholder: "选择日期", type: "date" },
  ],
  async execute(values) {
    const channelCode = required(values, "channelCode", "支付渠道");
    const environment = required(values, "environment", "环境");
    if (channelCode !== "WECHAT_PAY" && channelCode !== "ALIPAY") throw new Error("支付渠道无效。");
    if (environment !== "PRODUCTION" && environment !== "SANDBOX") throw new Error("支付环境无效。");
    const body = {
      channelCode,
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
    } satisfies PaymentCreate;
    ensureAction(await api.POST("/api/admin/v1/payment-channel-configurations", { body }), "支付配置草稿创建失败。");
  },
};

function paymentLifecycle(
  key: string,
  label: string,
  endpoint: "validate" | "publish" | "disable" | "restore-as-draft",
  statuses: readonly string[],
  tone: ResourceAction["tone"],
  description: string,
): ResourceAction {
  return {
    key,
    label,
    description,
    recovery: endpoint === "restore-as-draft" ? "新草稿独立保存，历史版本保持不变。" : "保留配置历史，可从历史版本恢复为新草稿。",
    tone,
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: tone === "danger" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const configurationId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/payment-channel-configurations/{configurationId}/validate", { params: { path: { configurationId } } })
          : endpoint === "publish"
            ? await api.POST("/api/admin/v1/payment-channel-configurations/{configurationId}/publish", { params: { path: { configurationId } } })
            : endpoint === "disable"
              ? await api.POST("/api/admin/v1/payment-channel-configurations/{configurationId}/disable", { params: { path: { configurationId } } })
              : await api.POST("/api/admin/v1/payment-channel-configurations/{configurationId}/restore-as-draft", { params: { path: { configurationId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

const validatePayment = paymentLifecycle("validate-payment", "真实校验", "validate", ["DRAFT", "ERROR"], "primary", "连接真实支付供应商校验证书、签名与连通性，可能产生外部请求。");
const publishPayment = paymentLifecycle("publish-payment", "发布配置", "publish", ["READY_TO_PUBLISH"], "danger", "发布后该配置可参与真实下单和退款。");
const disablePayment = paymentLifecycle("disable-payment", "停用配置", "disable", ["ACTIVE"], "danger", "停用会影响新订单或退款，后端会阻止非法停用最后一个可用渠道。");
const restorePayment = paymentLifecycle(
  "restore-payment",
  "恢复为新草稿",
  "restore-as-draft",
  ["ACTIVE", "DISABLED", "ERROR"],
  "warning",
  "从历史配置复制非敏感字段并创建新草稿，敏感凭据仍只保留引用。",
);

const reprocessCallback: ResourceAction = {
  key: "reprocess-callback",
  label: "重处理回调",
  description: "仅对签名合法但业务处理失败的回调执行幂等重处理。",
  recovery: "后端保证不会重复增加积分；处理记录和原始摘要均保留。",
  tone: "warning",
  fields: [],
  visible: (row) => row.status === "ERROR" || row.status === "REJECTED",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const callbackId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/payment-callbacks/{callbackId}/reprocess", { params: { path: { callbackId } } }), "支付回调重处理失败。");
  },
};

const createReconciliation: ResourceAction = {
  key: "create-reconciliation",
  label: "创建真实对账",
  description: "按渠道和日期异步拉取上游账单，与本地充值订单逐项比对。",
  recovery: "对账记录不会覆盖订单；失败后可查明外部原因并重新创建任务。",
  tone: "primary",
  fields: [
    {
      key: "channelCode",
      label: "支付渠道",
      placeholder: "选择渠道",
      type: "select",
      required: true,
      options: [
        { label: "微信支付", value: "WECHAT_PAY" },
        { label: "支付宝", value: "ALIPAY" },
      ],
    },
    { key: "date", label: "对账日期", placeholder: "今天或过去日期", type: "date", required: true },
  ],
  async execute(values) {
    const channelCode = required(values, "channelCode", "支付渠道");
    if (channelCode !== "WECHAT_PAY" && channelCode !== "ALIPAY") throw new Error("支付渠道无效。");
    const body = { channelCode, date: required(values, "date", "对账日期") } satisfies ReconciliationCreate;
    ensureAction(await api.POST("/api/admin/v1/reconciliations", { body }), "真实对账任务创建失败。");
  },
};

function invoiceRecord(key: string, label: string, endpoint: "issue-records" | "reversal-records", status: string): ResourceAction {
  return {
    key,
    label,
    description: endpoint === "issue-records" ? "登记已经真实开具的发票号码和文件资源。" : "登记已经真实完成的红冲结果。",
    recovery: "登记记录不会被删除；如信息有误需按财务流程创建可追溯的更正记录。",
    tone: "danger",
    fields: [
      { key: "invoiceNumber", label: "发票号码", placeholder: "真实发票号码", required: true },
      { key: "occurredAt", label: "发生日期", placeholder: "选择日期", type: "date" },
    ],
    visible: (row) => row.status === status,
    confirmationText: (row) => row?.id,
    async execute(values, row) {
      const requestId = requireRow(row).id;
      const body = {
        invoiceNumber: required(values, "invoiceNumber", "发票号码"),
        occurredAt: dateTime(values, "occurredAt"),
      } satisfies InvoiceIssue;
      const result =
        endpoint === "issue-records"
          ? await api.POST("/api/admin/v1/invoice-requests/{requestId}/issue-records", { params: { path: { requestId } }, body })
          : await api.POST("/api/admin/v1/invoice-requests/{requestId}/reversal-records", { params: { path: { requestId } }, body });
      ensureAction(result, `${label}失败。`);
    },
  };
}

const acceptInvoice: ResourceAction = {
  key: "accept-invoice",
  label: "受理申请",
  description: "确认开票申请进入真实处理流程。",
  recovery: "受理记录保留；后续必须登记真实发票或按业务规则处理。",
  tone: "primary",
  fields: [],
  visible: (row) => row.status === "PENDING",
  async execute(_values, row) {
    const requestId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/invoice-requests/{requestId}/accept", { params: { path: { requestId } } }), "发票申请受理失败。");
  },
};
const issueInvoice = invoiceRecord("issue-invoice", "登记开票", "issue-records", "PENDING");
const reverseInvoice = invoiceRecord("reverse-invoice", "登记红冲", "reversal-records", "ISSUED");

async function requestVersion(rowId: string): Promise<ReadonlyMap<string, string>> {
  const detail = ensureAction(await api.GET("/api/admin/v1/user-service-requests/{requestId}", { params: { path: { requestId: rowId } } }), "用户请求详情加载失败。");
  return new Map([["lockVersion", detail.lockVersion ?? ""]]);
}

const acceptServiceRequest: ResourceAction = {
  key: "accept-request",
  label: "受理请求",
  description: "受理后进入真实处理队列，不代表业务已经完成。",
  recovery: "可以继续追加处理记录，最终由解决接口执行业务校验。",
  tone: "primary",
  fields: [],
  visible: (row) => row.status === "SUBMITTED",
  async execute(_values, row) {
    const requestId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/user-service-requests/{requestId}/accept", { params: { path: { requestId } } }), "用户请求受理失败。");
  },
};

const addProcessingRecord: ResourceAction = {
  key: "add-processing-record",
  label: "追加处理记录",
  description: "写入本次真实核查或处理内容，不直接改变最终业务结果。",
  recovery: "处理记录不可删除，可继续追加更正说明。",
  tone: "primary",
  fields: [
    { key: "content", label: "处理内容", placeholder: "记录核查依据、执行步骤和当前结果", type: "textarea", required: true },
    { key: "lockVersion", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "ACCEPTED" || row.status === "PROCESSING",
  initialValues: (row) => requestVersion(requireRow(row).id),
  async execute(values, row) {
    const requestId = requireRow(row).id;
    const body = { content: required(values, "content", "处理内容"), lockVersion: required(values, "lockVersion", "资源版本") } satisfies ProcessingRecord;
    ensureAction(await api.POST("/api/admin/v1/user-service-requests/{requestId}/processing-records", { params: { path: { requestId } }, body }), "处理记录追加失败。");
  },
};

const resolveServiceRequest: ResourceAction = {
  key: "resolve-request",
  label: "完成请求",
  description: "按真实业务核查结果解决或拒绝请求；后端会检查未完成任务、支付、退款和法定留存条件。",
  recovery: "最终结果保留在请求记录中；业务数据不会被前端强制覆盖。",
  tone: "danger",
  fields: [
    {
      key: "resolution",
      label: "处理结果",
      placeholder: "选择结果",
      type: "select",
      required: true,
      options: [
        { label: "已解决", value: "RESOLVED" },
        { label: "拒绝", value: "REJECTED" },
      ],
    },
    { key: "summary", label: "结果摘要", placeholder: "写明业务核查结果和依据", type: "textarea", required: true },
    { key: "lockVersion", label: "资源版本", placeholder: "自动读取", required: true },
  ],
  visible: (row) => row.status === "ACCEPTED" || row.status === "PROCESSING",
  confirmationText: (row) => row?.id,
  initialValues: (row) => requestVersion(requireRow(row).id),
  async execute(values, row) {
    const requestId = requireRow(row).id;
    const resolution = required(values, "resolution", "处理结果");
    if (resolution !== "RESOLVED" && resolution !== "REJECTED") throw new Error("处理结果无效。");
    const body = { resolution, summary: required(values, "summary", "结果摘要"), lockVersion: required(values, "lockVersion", "资源版本") } satisfies ResolveRequest;
    ensureAction(await api.POST("/api/admin/v1/user-service-requests/{requestId}/resolve", { params: { path: { requestId } }, body }), "用户请求完成失败。");
  },
};

export const billingServiceActionMap: PageActionMap = {
  payments: {
    configurations: { actions: [createPaymentConfiguration], rowActions: [validatePayment, publishPayment, disablePayment, restorePayment] },
    callbacks: { rowActions: [reprocessCallback] },
    reconciliations: { actions: [createReconciliation] },
  },
  invoices: { requests: { rowActions: [acceptInvoice, issueInvoice, reverseInvoice] } },
  requests: { requests: { rowActions: [acceptServiceRequest, addProcessingRecord, resolveServiceRequest] } },
};
