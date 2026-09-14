import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import { fallback, formatDateTime, formatFen, formatInteger } from "@/utils/format";
import type { ResourceDefinition } from "../../display";
import { toneOf } from "../../display";
import { pageOf } from "../helpers";

type S = components["schemas"];
type Channel = S["com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentChannelResponse"];
type Configuration = S["com.dongclaw.backend.module.payment.model.response.PaymentConfigurationResponse"];
type Callback = S["com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentCallbackResponse"];
type Reconciliation = S["com.dongclaw.backend.module.payment.model.response.admin.PaymentReconciliationResponse"];
type Invoice = S["com.dongclaw.backend.module.payment.model.response.admin.AdminInvoiceRequestResponse"];
type InvoiceConfiguration = S["com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels.Response"];
type RequestItem = S["com.dongclaw.backend.module.supportrequest.model.ServiceRequestResponses.Summary"];

export const paymentDefinitions: readonly ResourceDefinition[] = [
  {
    key: "payments",
    title: "支付渠道",
    description: "分别维护微信支付和支付宝渠道，查看真实校验、回调与对账状态。",
    notice: "私钥、API v3 密钥和其他敏感凭据只显示引用或脱敏摘要，后端不会回读明文。",
    views: [
      {
        key: "overview",
        label: "渠道总览",
        columns: ["渠道", "环境", "配置状态", "创建订单", "退款", "今日订单", "成功率", "最近校验", "最近支付", "证书到期", "生效版本"],
        keywordPlaceholder: "渠道名称",
        async load(p) {
          const r = await api.GET("/api/admin/v1/payment-channels", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                keyword: p.keyword,
              },
            },
          });
          return pageOf<Channel>(r, "支付渠道加载失败。", (i) => ({
            id: fallback(i.channelCode),
            cells: [
              fallback(i.channelCode),
              fallback(i.environment),
              fallback(i.configurationStatus),
              i.createOrderEnabled ? "已启用" : "未启用",
              i.refundEnabled ? "已启用" : "未启用",
              formatInteger(i.todayOrders),
              fallback(i.successRate),
              formatDateTime(i.lastValidatedAt),
              formatDateTime(i.lastPaymentAt),
              formatDateTime(i.certificateExpiresAt),
              fallback(i.activeVersion),
            ],
            status: fallback(i.configurationStatus),
            statusTone: toneOf(i.configurationStatus),
            detailPath: `/billing/payments/channel/${i.channelCode}`,
          }));
        },
      },
      {
        key: "configurations",
        label: "配置版本",
        columns: ["配置编号", "渠道", "名称", "版本", "环境", "商户号", "最近校验", "最近支付", "发布时间"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/payment-channel-configurations", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "updatedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<Configuration>(r, "支付配置加载失败。", (i) => ({
            id: fallback(i.configurationId),
            cells: [
              fallback(i.configurationId),
              fallback(i.channelCode),
              fallback(i.channelName),
              fallback(i.configurationVersion),
              fallback(i.environment),
              fallback(i.merchantId),
              formatDateTime(i.lastValidatedAt),
              formatDateTime(i.lastPaymentAt),
              formatDateTime(i.publishedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
      {
        key: "callbacks",
        label: "支付回调",
        columns: ["回调编号", "渠道", "订单编号", "事件类型", "金额", "签名", "处理结果", "渠道事件号", "创建时间", "处理时间"],
        keywordPlaceholder: "回调、订单或渠道事件编号",
        async load(p) {
          const r = await api.GET("/api/admin/v1/payment-callbacks", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                keyword: p.keyword,
              },
            },
          });
          return pageOf<Callback>(r, "支付回调加载失败。", (i) => ({
            id: fallback(i.callbackId),
            cells: [
              fallback(i.callbackId),
              fallback(i.channelCode),
              fallback(i.orderId),
              fallback(i.eventType),
              formatFen(i.amountFen),
              i.signatureValid ? "有效" : "无效",
              fallback(i.processingCode),
              fallback(i.providerEventId),
              formatDateTime(i.createdAt),
              formatDateTime(i.processedAt),
            ],
            status: fallback(i.processingStatus),
            statusTone: toneOf(i.processingStatus),
            detailPath: `/billing/payments/callback/${i.callbackId}`,
          }));
        },
      },
      {
        key: "reconciliations",
        label: "退款与对账",
        columns: ["对账编号", "渠道", "日期", "渠道记录", "本地记录", "差异数", "渠道金额", "本地金额", "结果", "完成时间"],
        keywordPlaceholder: "渠道或对账编号",
        async load(p) {
          const r = await api.GET("/api/admin/v1/reconciliations", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                keyword: p.keyword,
              },
            },
          });
          return pageOf<Reconciliation>(r, "支付对账加载失败。", (i) => ({
            id: fallback(i.reconciliationId),
            cells: [
              fallback(i.reconciliationId),
              fallback(i.channelCode),
              fallback(i.date),
              formatInteger(i.providerRecordCount),
              formatInteger(i.localRecordCount),
              formatInteger(i.mismatchCount),
              formatFen(i.providerTotalFen),
              formatFen(i.localTotalFen),
              fallback(i.resultMessage ?? i.resultCode),
              formatDateTime(i.completedAt),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/billing/payments/reconciliation/${i.reconciliationId}`,
          }));
        },
      },
    ],
  },
  {
    key: "invoices",
    title: "发票管理",
    description: "处理真实开票请求、发票号码、发票文件与退款后的红冲状态。",
    views: [
      {
        key: "requests",
        label: "发票申请",
        columns: ["申请编号", "用户编号", "订单号", "可开票金额", "发票类型", "抬头", "收件邮箱", "申请时间", "发票号码", "开票时间", "红冲状态"],
        keywordPlaceholder: "申请、订单或用户编号",
        async load(p) {
          const r = await api.GET("/api/admin/v1/invoice-requests", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                keyword: p.keyword,
              },
            },
          });
          return pageOf<Invoice>(r, "发票申请加载失败。", (i) => ({
            id: fallback(i.requestId),
            cells: [
              fallback(i.requestId),
              fallback(i.userId),
              fallback(i.orderNumber ?? i.orderId),
              formatFen(i.invoiceableAmount),
              fallback(i.invoiceType),
              fallback(i.title),
              fallback(i.recipientEmail),
              formatDateTime(i.requestedAt),
              fallback(i.invoiceNumber),
              formatDateTime(i.issuedAt),
              fallback(i.reversalStatus),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            detailPath: `/billing/invoices/${i.requestId}`,
          }));
        },
      },
      {
        key: "configurations",
        label: "开票配置",
        columns: ["配置编号", "版本", "模式", "企业名称", "税号摘要", "联系邮箱", "服务商", "最近校验", "发布时间", "资源版本"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/invoice-configurations", {
            params: { query: { pageNo: p.pageNo, pageSize: p.pageSize, sortBy: "updatedAt", sortDirection: "DESC" } },
          });
          return pageOf<InvoiceConfiguration>(r, "开票配置加载失败。", (i) => ({
            id: fallback(i.configId),
            cells: [
              fallback(i.configId),
              fallback(i.configurationVersion),
              fallback(i.mode),
              fallback(i.enterpriseName),
              fallback(i.taxpayerNumberMasked),
              fallback(i.contactEmailMasked),
              fallback(i.providerName),
              formatDateTime(i.lastValidatedAt),
              formatDateTime(i.publishedAt),
              fallback(i.version),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
            actionData: new Map([
              ["mode", String(i.mode ?? "")],
              ["enterpriseName", String(i.enterpriseName ?? "")],
              ["providerName", String(i.providerName ?? "")],
              ["providerApiUri", String(i.providerApiUri ?? "")],
              ["credentialId", String(i.credentialId ?? "")],
              ["version", String(i.version ?? "")],
            ]),
          }));
        },
      },
    ],
  },
  {
    key: "requests",
    title: "用户请求",
    description: "集中处理账号注销、个人信息、支付争议、登录申诉和 U 盘重新绑定请求。",
    views: [
      {
        key: "requests",
        label: "请求队列",
        columns: ["请求编号", "用户编号", "类型", "来源", "优先级", "提交时间", "最后处理", "截止时间", "关联对象"],
        async load(p) {
          const r = await api.GET("/api/admin/v1/user-service-requests", {
            params: {
              query: {
                pageNo: p.pageNo,
                pageSize: p.pageSize,
                sortBy: "submittedAt",
                sortDirection: "DESC",
              },
            },
          });
          return pageOf<RequestItem>(r, "用户请求加载失败。", (i) => ({
            id: fallback(i.requestId),
            cells: [
              fallback(i.requestId),
              fallback(i.userId),
              fallback(i.type),
              fallback(i.source),
              fallback(i.priority),
              formatDateTime(i.submittedAt),
              formatDateTime(i.lastProcessedAt),
              formatDateTime(i.deadline),
              fallback(i.relatedObjectId),
            ],
            status: fallback(i.status),
            statusTone: toneOf(i.status),
          }));
        },
      },
    ],
  },
];
