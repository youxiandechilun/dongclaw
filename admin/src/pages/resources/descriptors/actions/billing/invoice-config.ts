import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { ensureAction, optional, required, requireRow } from "../core/shared";
import { credentialOptions } from "../core/options";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type InvoiceCreate = S["com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels.Create"];
type InvoiceUpdate = S["com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels.Update"];

const fields = [
  {
    key: "mode",
    label: "开票模式",
    placeholder: "选择模式",
    type: "select" as const,
    required: true,
    options: [
      { label: "人工开票", value: "MANUAL" },
      { label: "电子发票", value: "ELECTRONIC" },
    ],
  },
  { key: "enterpriseName", label: "企业名称", placeholder: "真实开票主体", required: true },
  { key: "taxpayerNumber", label: "纳税人识别号", placeholder: "完整税号，查询后只显示脱敏摘要", type: "password" as const, required: true },
  { key: "contactEmail", label: "联系邮箱", placeholder: "完整联系邮箱，查询后脱敏", required: true },
  { key: "providerName", label: "电子发票服务商", placeholder: "电子模式时填写" },
  { key: "providerApiUri", label: "服务商 API 地址", placeholder: "电子模式真实 HTTPS 地址" },
  { key: "credentialId", label: "服务商凭据", placeholder: "选择已安全保存的电子发票凭据", type: "select" as const, loadOptions: () => credentialOptions(["ELECTRONIC_INVOICE_PROVIDER_SECRET"]) },
] as const;

function valuesOf(values: ReadonlyMap<string, string>): Omit<InvoiceUpdate, "version"> {
  const mode = required(values, "mode", "开票模式");
  if (mode !== "MANUAL" && mode !== "ELECTRONIC") throw new Error("开票模式无效。");
  return {
    mode,
    enterpriseName: required(values, "enterpriseName", "企业名称"),
    taxpayerNumber: required(values, "taxpayerNumber", "纳税人识别号"),
    contactEmail: required(values, "contactEmail", "联系邮箱"),
    providerName: optional(values, "providerName"),
    providerApiUri: optional(values, "providerApiUri"),
    credentialId: optional(values, "credentialId"),
  };
}

const createInvoiceConfiguration: ResourceAction = {
  key: "create-invoice-configuration",
  label: "创建开票配置草稿",
  description: "创建人工或电子发票服务配置；税号、邮箱和服务商凭据不会在后续查询中回显明文。",
  recovery: "草稿不影响开票流程；真实校验失败时保留输入供修正。",
  tone: "primary",
  fields,
  async execute(values) {
    const body = valuesOf(values) satisfies InvoiceCreate;
    ensureAction(await api.POST("/api/admin/v1/invoice-configurations", { body }), "开票配置草稿创建失败。");
  },
};

const editInvoiceConfiguration: ResourceAction = {
  key: "edit-invoice-configuration",
  label: "编辑开票配置草稿",
  description: "保留可回读非敏感字段，税号和联系邮箱需重新输入完整值。",
  recovery: "接口失败时保留本次输入；已发布配置通过新草稿调整。",
  tone: "primary",
  fields: [...fields, { key: "version", label: "资源版本", placeholder: "自动读取", required: true }],
  visible: (row) => row.status === "DRAFT" || row.status === "ERROR",
  async initialValues(row) {
    const item = requireRow(row);
    const data = item.actionData;
    if (!data) throw new Error("开票配置缺少编辑元数据，请刷新后重试。");
    return new Map([...data, ["taxpayerNumber", ""], ["contactEmail", ""]]);
  },
  async execute(values, row) {
    const configId = requireRow(row).id;
    const body = { ...valuesOf(values), version: required(values, "version", "资源版本") } satisfies InvoiceUpdate;
    ensureAction(await api.PATCH("/api/admin/v1/invoice-configurations/{configId}", { params: { path: { configId } }, body }), "开票配置草稿更新失败。");
  },
};

function lifecycle(endpoint: "validate" | "publish", label: string, statuses: readonly string[]): ResourceAction {
  return {
    key: `invoice-${endpoint}`,
    label,
    description: endpoint === "validate" ? "校验企业信息；电子模式会真实访问发票服务商，未接入时如实返回依赖错误。" : "发布后开票流程使用该配置版本。",
    recovery: "配置历史保留；校验失败可继续修改草稿，发布后通过新草稿调整。",
    tone: endpoint === "publish" ? "danger" : "primary",
    fields: [],
    visible: (row) => statuses.includes(row.status ?? ""),
    confirmationText: endpoint === "publish" ? (row) => row?.id : undefined,
    async execute(_values, row) {
      const configId = requireRow(row).id;
      const result =
        endpoint === "validate"
          ? await api.POST("/api/admin/v1/invoice-configurations/{configId}/validate", { params: { path: { configId } } })
          : await api.POST("/api/admin/v1/invoice-configurations/{configId}/publish", { params: { path: { configId } } });
      ensureAction(result, `${label}失败。`);
    },
  };
}

export const invoiceConfigurationActionMap: PageActionMap = {
  invoices: {
    configurations: {
      actions: [createInvoiceConfiguration],
      rowActions: [editInvoiceConfiguration, lifecycle("validate", "真实校验", ["DRAFT", "ERROR"]), lifecycle("publish", "发布开票配置", ["READY"])],
    },
  },
};
